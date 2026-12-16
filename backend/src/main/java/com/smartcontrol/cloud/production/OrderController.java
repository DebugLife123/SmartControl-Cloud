package com.smartcontrol.cloud.production;

import com.fasterxml.jackson.databind.JsonNode;
import java.security.Principal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController @RequestMapping("/api/orders")
class OrderController {
    record Draft(String code,String batch,long workshopId,Integer quantity,Long teamId,Long routeId) {}
    record Move(String state,Integer version) {}
    private static final Map<String,String> PREVIOUS=Map.of("RELEASED","DRAFT","RUNNING","RELEASED","DONE","RUNNING");
    private final JdbcTemplate db; private final WorkshopScope scope; private final CommandReceipts receipts;
    OrderController(JdbcTemplate db,WorkshopScope scope,CommandReceipts receipts){this.db=db;this.scope=scope;this.receipts=receipts;}
    @GetMapping List<Map<String,Object>> list(Principal user){return db.queryForList(WorkshopScope.ORDERS+" ORDER BY o.code",user.getName());}
    @GetMapping("/{code}") @Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    Map<String,Object> detail(Principal user,@PathVariable String code){
        var order=scope.order(user.getName(),code);
        order.put("history",db.queryForList("SELECT * FROM order_history WHERE order_code=? ORDER BY version",code));
        order.put("operations",db.queryForList("SELECT id,seq,code,name,role_code,state,version,started_at,completed_at FROM order_operation WHERE order_code=? ORDER BY seq",code));
        return order;
    }
    @GetMapping("/options/teams") List<Map<String,Object>> teamOptions(Principal user,@RequestParam long workshopId){
        scope.workshop(user.getName(),workshopId);
        return db.queryForList("SELECT t.id,t.name,t.workshop_id FROM team t JOIN user_authorized_team uat ON uat.team_id=t.id WHERE uat.username=? AND t.workshop_id=? ORDER BY t.id",user.getName(),workshopId);
    }
    @GetMapping("/options/routes") List<Map<String,Object>> routes(Principal user,@RequestParam long workshopId){
        scope.workshop(user.getName(),workshopId);
        return db.queryForList("SELECT id,code,name,version FROM process_route WHERE workshop_id=? AND active ORDER BY code,version DESC",workshopId);
    }
    @PostMapping @Transactional
    JsonNode create(Principal user,@RequestHeader("Idempotency-Key") UUID key,@RequestBody Draft form){
        String actor=user.getName();scope.role(actor,"PLANNER");scope.workshop(actor,form.workshopId());
        if(!identifier(form.code())||!identifier(form.batch())||form.quantity()==null||form.quantity()<1||form.quantity()>1000)throw new ResponseStatusException(BAD_REQUEST);
        Long team=form.teamId();
        if(team==null) team=db.queryForObject("SELECT t.id FROM team t JOIN user_authorized_team uat ON uat.team_id=t.id WHERE uat.username=? AND t.workshop_id=? ORDER BY t.id LIMIT 1",Long.class,actor,form.workshopId());
        scope.team(actor,team);
        if(!db.queryForObject("SELECT EXISTS(SELECT 1 FROM team WHERE id=? AND workshop_id=?)",Boolean.class,team,form.workshopId()))throw new ResponseStatusException(BAD_REQUEST);
        Long route=form.routeId();
        if(route==null) route=db.queryForObject("SELECT id FROM process_route WHERE workshop_id=? AND active ORDER BY version DESC,id LIMIT 1",Long.class,form.workshopId());
        if(!db.queryForObject("SELECT EXISTS(SELECT 1 FROM process_route WHERE id=? AND workshop_id=? AND active)",Boolean.class,route,form.workshopId()))throw new ResponseStatusException(BAD_REQUEST);
        final long assignedTeam=team,assignedRoute=route;
        Draft normalized=new Draft(form.code(),form.batch(),form.workshopId(),form.quantity(),assignedTeam,assignedRoute);
        return receipts.once(actor,"create",key,normalized,()->{
            if(com.smartcontrol.cloud.SqlWrites.claim(db,"INSERT INTO production_order(code,batch,workshop_id,quantity,state,team_id,route_id) VALUES (?,?,?,?,'DRAFT',?,?)",form.code(),form.batch(),form.workshopId(),form.quantity(),assignedTeam,assignedRoute)==0)throw new ResponseStatusException(CONFLICT);
            db.batchUpdate("INSERT INTO board(sn,order_code) VALUES (?,?)",java.util.stream.IntStream.rangeClosed(1,form.quantity()).mapToObj(n->new Object[]{form.batch()+String.format(java.util.Locale.ROOT,"-%04d",n),form.code()}).toList());
            audit(form.code(),0,"DRAFT",actor);return scope.order(actor,form.code());
        });
    }
    @PostMapping("/{code}/transitions") @Transactional
    JsonNode move(Principal user,@PathVariable String code,@RequestHeader("Idempotency-Key") UUID key,@RequestBody Move move){
        String actor=user.getName();scope.role(actor,"PLANNER");scope.order(actor,code);
        if(move.version()==null||move.state()==null||!PREVIOUS.containsKey(move.state()))throw new ResponseStatusException(BAD_REQUEST);
        return receipts.once(actor,"transition",key,List.of(code,move),()->{
            if("DONE".equals(move.state())&&db.queryForObject("SELECT count(*) FROM order_operation WHERE order_code=? AND state<>'COMPLETED'",Integer.class,code)>0)throw new ResponseStatusException(CONFLICT,"仍有未完成工序");
            if(db.update("UPDATE production_order SET state=?,version=version+1 WHERE code=? AND version=? AND state=?",move.state(),code,move.version(),PREVIOUS.get(move.state()))!=1)throw new ResponseStatusException(CONFLICT);
            if("RELEASED".equals(move.state())) snapshot(code,actor);
            audit(code,move.version()+1,move.state(),actor);return detail(user,code);
        });
    }
    private void snapshot(String code,String actor){
        if(db.queryForObject("SELECT count(*) FROM order_operation WHERE order_code=?",Integer.class,code)>0)return;
        db.update("""
          INSERT INTO order_operation(order_code,route_operation_id,seq,code,name,role_code)
          SELECT o.code,ro.id,ro.seq,ro.code,ro.name,ro.role_code FROM production_order o JOIN route_operation ro ON ro.route_id=o.route_id WHERE o.code=? ORDER BY ro.seq
          """,code);
        if(db.queryForObject("SELECT count(*) FROM order_operation WHERE order_code=?",Integer.class,code)==0)throw new ResponseStatusException(CONFLICT,"工艺路线没有工序");
        db.update("INSERT INTO operation_history(order_code,operation_id,version,state,action,actor) SELECT order_code,id,0,state,'SNAPSHOT',? FROM order_operation WHERE order_code=?",actor,code);
    }
    private boolean identifier(String value){return value!=null&&value.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");}
    private void audit(String code,int version,String state,String actor){db.update("INSERT INTO order_history(order_code,version,state,actor) VALUES (?,?,?,?)",code,version,state,actor);}
}
