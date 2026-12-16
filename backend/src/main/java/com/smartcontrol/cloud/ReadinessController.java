package com.smartcontrol.cloud;

import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
class ReadinessController {
    private final JdbcTemplate db;
    ReadinessController(JdbcTemplate db) { this.db=db; }
    @GetMapping("/health/ready") Map<String,String> ready() {
        boolean delayed=Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM outbox_event WHERE status='DEAD' OR (status='PENDING' AND last_error IS NOT NULL))",Boolean.class));
        return Map.of("status","UP","dispatch",delayed?"DEGRADED":"READY");
    }
}
