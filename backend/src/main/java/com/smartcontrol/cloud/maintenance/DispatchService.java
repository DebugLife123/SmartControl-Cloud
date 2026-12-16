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
            SELECT cast(event_id as char) FROM outbox_event WHERE status IN ('PENDING','PUBLISHED') AND next_attempt_at <= now()
            ORDER BY next_attempt_at LIMIT 1 FOR UPDATE SKIP LOCKED
            """, String.class);
        if (rows.isEmpty()) return false;
        UUID id = UUID.fromString(rows.get(0));
        try {
            publisher.send(id);
            db.update("""
                UPDATE outbox_event SET status='PUBLISHED',
                attempts=attempts+1, published_at=now(),next_attempt_at=now()+interval 60 second,last_error=null WHERE event_id=?
                """,id.toString());
        } catch (Exception failure) {
            db.update("""
                UPDATE outbox_event SET status=CASE WHEN failures>=7 THEN 'DEAD' ELSE 'PENDING' END,
                attempts=attempts+1,failures=failures+1,next_attempt_at=now()+ interval (1 << least(attempts,6)) second,last_error=? WHERE event_id=?
                """, failure.getClass().getSimpleName(),id.toString());
        }
        return true;
    }
    @Transactional
    public void consume(UUID event) {
        var rows=db.queryForList("SELECT aggregate_id FROM outbox_event WHERE event_id=? AND status<>'DONE' FOR UPDATE",Long.class,event.toString());
        if(rows.isEmpty()) return;
        var tickets=db.queryForList("SELECT id FROM repair_ticket WHERE alarm_id=?",Long.class,rows.get(0));
        if(tickets.isEmpty()){long ticket=com.smartcontrol.cloud.SqlWrites.insert(db,"INSERT INTO repair_ticket(alarm_id) VALUES (?)",rows.get(0));db.update("INSERT INTO repair_history(ticket_id,version,action) VALUES (?,0,'CREATE')",ticket);}
        db.update("UPDATE outbox_event SET status='DONE',processed_at=now(),last_error=null WHERE event_id=?",event.toString());
    }
}
