package com.smartcontrol.cloud.maintenance;

import java.security.Principal;
import java.util.*;
import com.smartcontrol.cloud.production.OrganizationScope;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController @RequestMapping("/api/admin/outbox")
class OutboxController {
    private final JdbcTemplate db; private final OrganizationScope scope;
    OutboxController(JdbcTemplate db,OrganizationScope scope){this.db=db;this.scope=scope;}
    private static final String EVENTS="""
        SELECT e.event_id,e.status,e.attempts,e.last_error,e.aggregate_id FROM outbox_event e
        JOIN device_alarm a ON a.id=e.aggregate_id JOIN device d ON d.id=a.device_id
        JOIN user_authorized_team s ON s.team_id=d.team_id WHERE s.username=?
        """;
    @GetMapping List<Map<String,Object>> list(Principal user){scope.role(user.getName(),"ADMIN");return db.queryForList(EVENTS+" ORDER BY e.created_at DESC LIMIT 200",user.getName());}
    @PostMapping("/{id}/replay") @Transactional Map<String,Object> replay(Principal user,@PathVariable UUID id){
        scope.role(user.getName(),"ADMIN");var rows=db.queryForList(EVENTS+" AND e.event_id=? FOR UPDATE",user.getName(),id.toString());
        if(rows.isEmpty())throw new ResponseStatusException(NOT_FOUND);
        if(!"DEAD".equals(rows.get(0).get("status")))throw new ResponseStatusException(CONFLICT);
        db.update("UPDATE outbox_event SET status='PENDING',attempts=0,failures=0,next_attempt_at=now() WHERE event_id=?",id.toString());
        db.update("INSERT INTO outbox_replay_audit(event_id,actor,note) VALUES (?,?,'manual replay')",id.toString(),user.getName());
        return Map.of("status","PENDING");
    }
}
