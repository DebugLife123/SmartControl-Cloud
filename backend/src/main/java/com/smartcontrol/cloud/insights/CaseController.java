package com.smartcontrol.cloud.insights;

import com.smartcontrol.cloud.production.WorkshopScope;
import java.security.Principal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController @RequestMapping("/api/repairs/{ticket}/cases")
class CaseController {
    private final JdbcTemplate db;
    CaseController(JdbcTemplate db){this.db=db;}
    private static final String MATCH="""
        SELECT c.id,c.model_code,c.kind,c.cause,c.treatment,c.closed_at,f.adopted FROM confirmed_case c
        JOIN user_authorized_team g ON g.team_id=c.team_id AND g.username=?
        LEFT JOIN case_feedback f ON f.case_id=c.id AND f.username=g.username AND f.ticket_id=?
        WHERE c.model_code=? AND c.kind=? AND c.id<>?
        """;
    private Map<String,Object> context(String actor,long id){return WorkshopScope.one(db.queryForList("""
        SELECT d.model_code,a.kind FROM repair_ticket t JOIN device_alarm a ON a.id=t.alarm_id JOIN device d ON d.id=a.device_id
        JOIN user_authorized_team g ON g.team_id=d.team_id WHERE g.username=? AND t.id=?
        """,actor,id));}
    @GetMapping List<Map<String,Object>> list(Principal actor,@PathVariable long ticket){var ctx=context(actor.getName(),ticket);
        return db.queryForList(MATCH+" ORDER BY c.closed_at DESC,c.id DESC LIMIT 10",actor.getName(),ticket,ctx.get("model_code"),ctx.get("kind"),ticket);}
    @PostMapping("/{id}") @Transactional Map<String,Boolean> feedback(Principal actor,@PathVariable long ticket,@PathVariable long id,@RequestParam boolean adopted){
        var ctx=context(actor.getName(),ticket);
        if(db.queryForList(MATCH+" AND c.id=?",actor.getName(),ticket,ctx.get("model_code"),ctx.get("kind"),ticket,id).isEmpty())throw new ResponseStatusException(NOT_FOUND);
        db.update("INSERT INTO case_feedback(username,ticket_id,case_id,adopted) VALUES (?,?,?,?) ON CONFLICT(username,ticket_id,case_id) DO UPDATE SET adopted=excluded.adopted,updated_at=now()",actor.getName(),ticket,id,adopted);
        return Map.of("adopted",adopted);
    }
}
