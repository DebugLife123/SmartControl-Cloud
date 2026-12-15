package com.smartcontrol.cloud;

import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
class ReadinessController {
    private final JdbcTemplate db;
    ReadinessController(JdbcTemplate db) { this.db=db; }
    @GetMapping("/health/ready") Map<String,String> ready() {
        db.queryForObject("SELECT count(*) FROM workshop", Integer.class);
        return Map.of("status","UP");
    }
}
