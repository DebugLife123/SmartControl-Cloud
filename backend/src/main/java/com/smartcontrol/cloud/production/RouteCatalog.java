package com.smartcontrol.cloud.production;

import java.security.Principal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

/** Templates are append-only. Existing drafts and released orders keep their selected version. */
@RestController @RequestMapping("/api/admin/routes")
class RouteCatalog {
    record Step(String code,String name,String role) {}
    record Revision(long workshop,String code,String name,List<Step> steps) {}
    private final JdbcTemplate db; private final OrganizationScope scope;private final CommandReceipts receipts;
    RouteCatalog(JdbcTemplate db,OrganizationScope scope,CommandReceipts receipts){this.db=db;this.scope=scope;this.receipts=receipts;}
    @PostMapping @Transactional Object revise(Principal principal,@RequestHeader("Idempotency-Key")UUID key,@RequestBody Revision form){
        String actor=principal.getName();scope.requireEitherRole(actor,"ADMIN","PLANT_MANAGER");scope.workshop(actor,form.workshop());
        if(!db.queryForObject("SELECT EXISTS(SELECT 1 FROM user_workshop WHERE username=? AND workshop_id=?) OR EXISTS(SELECT 1 FROM user_factory f JOIN workshop w ON w.factory_id=f.factory_id WHERE f.username=? AND w.id=?)",Boolean.class,actor,form.workshop(),actor,form.workshop()))throw new ResponseStatusException(FORBIDDEN);
        if(!code(form.code())||!label(form.name())||form.steps()==null||form.steps().isEmpty()||form.steps().size()>20)throw new ResponseStatusException(BAD_REQUEST);
        var seen=new HashSet<String>();for(var step:form.steps())if(step==null||!code(step.code())||!seen.add(step.code())||!label(step.name())||!("QUALITY".equals(step.role())||"OPERATOR".equals(step.role())))throw new ResponseStatusException(BAD_REQUEST);
        return receipts.once(actor,"route",key,form,()->{
            db.queryForObject("SELECT id FROM workshop WHERE id=? FOR UPDATE",Long.class,form.workshop());
            long routeId=com.smartcontrol.cloud.SqlWrites.insert(db,"INSERT INTO process_route(workshop_id,code,name,version) SELECT ?,?,?,coalesce(max(version),0)+1 FROM process_route WHERE workshop_id=? AND code=?",form.workshop(),form.code(),form.name(),form.workshop(),form.code());
            var row=db.queryForMap("SELECT id,version FROM process_route WHERE id=?",routeId);
            int seq=0;for(var step:form.steps())db.update("INSERT INTO route_operation(route_id,seq,code,name,role_code) VALUES (?,?,?,?,?)",row.get("id"),++seq,step.code(),step.name(),step.role());
            db.update("INSERT INTO audit_event(actor,event_type,target,detail) VALUES (?,'ROUTE_REVISION',?,?)",actor,form.code(),row.toString());return row;
        });
    }
    private boolean code(String s){return s!=null&&s.matches("[A-Z][A-Z0-9_-]{0,63}")&&!Set.of("ALL","UNASSIGNED").contains(s);}
    private boolean label(String s){return s!=null&&!s.isBlank()&&s.length()<=80;}
}
