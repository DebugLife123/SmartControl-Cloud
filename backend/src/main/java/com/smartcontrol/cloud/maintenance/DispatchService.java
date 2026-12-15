package com.smartcontrol.cloud.maintenance;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DispatchService {
    public interface Publisher { void send(UUID event) throws Exception; }
    private final JdbcTemplate db;
    public DispatchService(JdbcTemplate db) { this.db = db; }

    // Hold one row lock through a bounded broker call. A crash after send is a safe duplicate.
    @Transactional
    public boolean publishOne(Publisher publisher) {
        var rows = db.queryForList("""
            SELECT event_id FROM outbox_event WHERE status IN ('PENDING','PUBLISHED') AND next_attempt_at <= now()
            ORDER BY next_attempt_at LIMIT 1 FOR UPDATE SKIP LOCKED
            """, UUID.class);
        if (rows.isEmpty()) return false;
        UUID id = rows.get(0);
        try {
            publisher.send(id);
            db.update("""
                UPDATE outbox_event SET status=CASE WHEN attempts>=7 THEN 'DEAD' ELSE 'PUBLISHED' END,
                attempts=attempts+1, published_at=now(),next_attempt_at=now()+interval '60 seconds',last_error=null WHERE event_id=?
                """,id);
        } catch (Exception failure) {
            db.update("""
                UPDATE outbox_event SET status=CASE WHEN attempts>=7 THEN 'DEAD' ELSE 'PENDING' END,
                attempts=attempts+1,next_attempt_at=now()+ interval '1 second' * power(2,least(attempts,6)),last_error=? WHERE event_id=?
                """, failure.getClass().getSimpleName(),id);
        }
        return true;
    }
    @Transactional
    public void consume(UUID event) {
        var rows=db.queryForList("SELECT aggregate_id::bigint FROM outbox_event WHERE event_id=? AND status<>'DONE' FOR UPDATE",Long.class,event);
        if(rows.isEmpty()) return;
        var tickets=db.queryForList("INSERT INTO repair_ticket(alarm_id) VALUES (?) ON CONFLICT(alarm_id) DO NOTHING RETURNING id",Long.class,rows.get(0));
        if(!tickets.isEmpty()) db.update("INSERT INTO repair_history(ticket_id,version,action) VALUES (?,0,'CREATE')",tickets.get(0));
        db.update("UPDATE outbox_event SET status='DONE',processed_at=now(),last_error=null WHERE event_id=?",event);
    }
}
