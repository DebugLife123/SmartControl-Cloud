package com.smartcontrol.cloud.production;

import com.fasterxml.jackson.databind.JsonNode;
import java.security.Principal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
class OperationController {
    record Action(String action,Integer version,String note) {}
    private final JdbcTemplate db;private final WorkshopScope scope;private final CommandReceipts receipts;
    OperationController(JdbcTemplate db,WorkshopScope scope,CommandReceipts receipts){this.db=db;this.scope=scope;this.receipts=receipts;}
    @PostMapping("/api/orders/{code}/operations/{id}/actions") @Transactional
    JsonNode act(Principal principal,@PathVariable String code,@PathVariable long id,@RequestHeader("Idempotency-Key") UUID key,@RequestBody Action form){
        String actor=principal.getName();if(form.action()==null||form.version()==null)throw new ResponseStatusException(BAD_REQUEST);
        scope.order(actor,code);
        return receipts.once(actor,"operation:"+id,key,form,()->{
            var row=WorkshopScope.one(db.queryForList("SELECT op.*,o.state AS order_state FROM order_operation op JOIN production_order o ON o.code=op.order_code WHERE op.id=? AND op.order_code=? FOR UPDATE",id,code));
            if(!"RUNNING".equals(row.get("order_state")))throw new ResponseStatusException(CONFLICT);
            String opRole=(String)row.get("role_code"),action=form.action();
            String requiredRole=switch(action){case "PASS","FAIL"->"QUALITY";case "START","COMPLETE","PAUSE","RESUME","REWORK_START"->opRole;default->throw new ResponseStatusException(BAD_REQUEST);};
            scope.operationRole(actor,requiredRole,action.equals("PASS")||action.equals("FAIL"));
            long team=((Number)db.queryForObject("SELECT team_id FROM production_order WHERE code=?",Long.class,code)).longValue();scope.team(actor,team);
            String state=(String)row.get("state");int version=((Number)row.get("version")).intValue();if(version!=form.version())throw new ResponseStatusException(CONFLICT);
            if(action.equals("PASS")||action.equals("FAIL")){
                var inspection=db.queryForList("""
                    SELECT b.sn,(SELECT i.passed FROM inspection i WHERE i.sn=b.sn AND i.operation_id=? ORDER BY i.seq DESC LIMIT 1) AS passed
                    FROM board b WHERE b.order_code=?
                    """,id,code);
                if(inspection.size()!=db.queryForObject("SELECT quantity FROM production_order WHERE code=?",Integer.class,code)
                        || inspection.stream().anyMatch(x->x.get("passed")==null))throw new ResponseStatusException(CONFLICT,"尚有单板未完成当前工序检测");
                boolean failed=inspection.stream().anyMatch(x->Boolean.FALSE.equals(x.get("passed")));
                if(action.equals("PASS")&&failed)throw new ResponseStatusException(CONFLICT,"存在未复检合格的单板");
                if(action.equals("FAIL")&&!failed)throw new ResponseStatusException(CONFLICT,"无不合格检测记录");
            }
            String target=switch(action){
                case "START"->{if(!"WAITING".equals(state)||db.queryForObject("SELECT EXISTS(SELECT 1 FROM order_operation WHERE order_code=? AND seq<? AND state<>'COMPLETED')",Boolean.class,code,row.get("seq")))throw new ResponseStatusException(CONFLICT);yield "RUNNING";}
                case "COMPLETE"->{if(!"RUNNING".equals(state))throw new ResponseStatusException(CONFLICT);yield "WAITING_INSPECTION";}
                case "PASS"->{if(!"WAITING_INSPECTION".equals(state))throw new ResponseStatusException(CONFLICT);yield "COMPLETED";}
                case "FAIL"->{if(!"WAITING_INSPECTION".equals(state))throw new ResponseStatusException(CONFLICT);yield "REWORK";}
                case "REWORK_START"->{if(!"REWORK".equals(state))throw new ResponseStatusException(CONFLICT);yield "RUNNING";}
                case "PAUSE"->{if(!"RUNNING".equals(state))throw new ResponseStatusException(CONFLICT);yield "PAUSED";}
                case "RESUME"->{if(!"PAUSED".equals(state))throw new ResponseStatusException(CONFLICT);yield "RUNNING";}
                default->throw new ResponseStatusException(BAD_REQUEST);
            };
            String sql="UPDATE order_operation SET state=?,version=version+1"+("RUNNING".equals(target)&&"WAITING".equals(state)?",started_at=CURRENT_TIMESTAMP(6)":"")+("COMPLETED".equals(target)?",completed_at=CURRENT_TIMESTAMP(6)":"")+" WHERE id=? AND version=?";
            if(db.update(sql,target,id,version)!=1)throw new ResponseStatusException(CONFLICT);
            db.update("INSERT INTO operation_history(order_code,operation_id,version,state,action,actor,note) VALUES (?,?,?,?,?,?,?)",code,id,version+1,target,action,actor,form.note());
            return db.queryForList("SELECT id,seq,code,name,role_code,state,version FROM order_operation WHERE order_code=? ORDER BY seq",code);
        });
    }
    @GetMapping("/api/orders/{code}/operations") List<Map<String,Object>> list(Principal actor,@PathVariable String code){scope.order(actor.getName(),code);return db.queryForList("SELECT id,seq,code,name,role_code,state,version,started_at,completed_at FROM order_operation WHERE order_code=? ORDER BY seq",code);}
}
