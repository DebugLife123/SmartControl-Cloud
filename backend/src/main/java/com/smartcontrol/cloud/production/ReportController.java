package com.smartcontrol.cloud.production;

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
class ReportController {
    record Snapshot(Instant asOf, List<Map<String,Object>> batches, List<Map<String,Object>> workshops) {}
    private final JdbcTemplate db;

    ReportController(JdbcTemplate db) { this.db = db; }

    @GetMapping("/api/reports/quality")
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public Snapshot quality(Principal actor) {
        var batches = db.queryForList("""
            SELECT p.batch, p.inspected, p.first_passed AS firstPassed, p.first_pass_rate AS firstPassRate, w.name AS workshop
            FROM batch_first_pass p JOIN workshop w ON w.id=p.workshop_id
            JOIN production_order o ON o.code=p.code JOIN user_authorized_team uw ON uw.team_id=o.team_id WHERE uw.username=? ORDER BY w.id,p.batch
            """, actor.getName());
        var workshops = db.queryForList("""
            SELECT w.id, w.name, count(t.id) AS openTickets
            FROM user_authorized_team uw JOIN team tm ON tm.id=uw.team_id JOIN workshop w ON w.id=tm.workshop_id
            LEFT JOIN device d ON d.team_id=tm.id LEFT JOIN device_alarm a ON a.device_id=d.id
            LEFT JOIN repair_ticket t ON t.alarm_id=a.id AND t.state IN ('WAITING','WORKING','REVIEW')
            WHERE uw.username=? GROUP BY w.id ORDER BY w.id
            """, actor.getName());
        return new Snapshot(db.queryForObject("SELECT current_timestamp()", java.sql.Timestamp.class).toInstant(), batches, workshops);
    }
}
