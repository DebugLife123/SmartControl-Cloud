package com.smartcontrol.cloud.maintenance;

import com.smartcontrol.cloud.production.WorkshopScope;
import java.security.Principal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api")
class MaintenanceController {
    private static final String RECORDS = """
        SELECT a.id AS alarm_id, a.opened_at,a.opening_value,a.sample_count,a.recovered_at,a.recovery_value,
               t.id AS ticket_id,t.state,t.assignee,t.version,t.cause,t.treatment,t.closed_at,
               d.code AS device,d.name AS device_name,d.station,w.name AS workshop
        FROM device_alarm a JOIN device d ON d.id=a.device_id JOIN workshop w ON w.id=d.workshop_id
        JOIN user_authorized_team uw ON uw.team_id=d.team_id LEFT JOIN repair_ticket t ON t.alarm_id=a.id WHERE uw.username=?
        """;
    enum Action { CLAIM, SUBMIT, RETURN, APPROVE }
    record Update(Action action, Integer version, String cause, String treatment, String note) {}
    private final JdbcTemplate db;
    private final WorkshopScope scope;
    MaintenanceController(JdbcTemplate db, WorkshopScope scope) { this.db=db; this.scope=scope; }

    @GetMapping("/alarms")
    List<Map<String,Object>> alarms(Principal actor,@RequestParam(required=false) String device,
            @RequestParam(required=false) Boolean active,@RequestParam(required=false) Instant from,
            @RequestParam(required=false) Instant to) {
        if(from!=null && to!=null && from.isAfter(to)) throw new ResponseStatusException(BAD_REQUEST);
        StringBuilder sql=new StringBuilder(RECORDS);
        List<Object> args=new ArrayList<>(List.of(actor.getName()));
        if(device!=null && !device.isBlank()){sql.append(" AND d.code=?");args.add(device);}
        if(active!=null) sql.append(active?" AND a.recovered_at IS NULL":" AND a.recovered_at IS NOT NULL");
        if(from!=null){sql.append(" AND (a.recovered_at IS NULL OR a.recovered_at>=?)");args.add(Timestamp.from(from));}
        if(to!=null){sql.append(" AND a.opened_at<=?");args.add(Timestamp.from(to));}
        return db.queryForList(sql+" ORDER BY a.opened_at DESC,a.id DESC",args.toArray());
    }
    @GetMapping("/alarms/{id}")
    Map<String,Object> alarm(Principal actor,@PathVariable long id) {
        return WorkshopScope.one(db.queryForList(RECORDS+" AND a.id=?",actor.getName(),id));
    }
    @GetMapping("/repairs") List<Map<String,Object>> repairs(Principal actor) {
        return db.queryForList(RECORDS+" AND t.id IS NOT NULL ORDER BY t.id DESC",actor.getName());
    }
    @GetMapping("/repairs/{id}") @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> detail(Principal actor,@PathVariable long id) {
        var row=WorkshopScope.one(db.queryForList(RECORDS+" AND t.id=?",actor.getName(),id));
        row.put("history",db.queryForList("SELECT * FROM repair_history WHERE ticket_id=? ORDER BY version",id));
        return row;
    }
    @PostMapping("/repairs/{id}/actions") @Transactional
    public Map<String,Object> act(Principal principal,@PathVariable long id,@RequestBody Update form) {
        String actor=principal.getName();
        Action action=form.action();
        if(action==null || form.version()==null) throw new ResponseStatusException(BAD_REQUEST);
        boolean review=action==Action.RETURN || action==Action.APPROVE;
        scope.role(actor,review?"SUPERVISOR":"REPAIR");
        var row=WorkshopScope.one(db.queryForList(RECORDS+" AND t.id=? FOR UPDATE OF t",actor,id));
        if((review && actor.equals(row.get("assignee"))) || (action==Action.SUBMIT && !actor.equals(row.get("assignee"))))
            throw new ResponseStatusException(FORBIDDEN);
        String required=switch(action){case CLAIM->"WAITING"; case SUBMIT->"WORKING"; default->"REVIEW";};
        if(!required.equals(row.get("state")) || !form.version().equals(row.get("version"))) throw new ResponseStatusException(CONFLICT);
        switch(action){
            case CLAIM -> db.update("UPDATE repair_ticket SET state='WORKING',assignee=?,version=version+1 WHERE id=?",actor,id);
            case SUBMIT -> {
                if(blank(form.cause()) || blank(form.treatment())) throw new ResponseStatusException(BAD_REQUEST);
                db.update("UPDATE repair_ticket SET state='REVIEW',cause=?,treatment=?,version=version+1 WHERE id=?",form.cause(),form.treatment(),id);
            }
            case RETURN -> {
                if(blank(form.note())) throw new ResponseStatusException(BAD_REQUEST);
                db.update("UPDATE repair_ticket SET state='WORKING',version=version+1 WHERE id=?",id);
            }
            case APPROVE -> db.update("UPDATE repair_ticket SET state='CLOSED',closed_at=clock_timestamp(),version=version+1 WHERE id=?",id);
        }
        db.update("INSERT INTO repair_history(ticket_id,version,action,actor,note,cause,treatment) VALUES (?,?,?,?,?,?,?)",
                id,form.version()+1,action.name(),actor,review?form.note():null,
                action==Action.SUBMIT?form.cause():null,action==Action.SUBMIT?form.treatment():null);
        return detail(principal,id);
    }
    private static boolean blank(String value){return value==null || value.isBlank();}
}
