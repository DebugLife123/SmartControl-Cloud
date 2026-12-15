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
@RequestMapping("/api/orders")
class OrderController {
    record Draft(String code, String batch, long workshopId, int quantity) {}
    record Move(String state, Integer version) {}
    private static final Map<String,String> PREVIOUS = Map.of("RELEASED","DRAFT", "RUNNING","RELEASED", "DONE","RUNNING");
    private final JdbcTemplate db;
    private final WorkshopScope scope;
    private final CommandReceipts receipts;
    OrderController(JdbcTemplate db, WorkshopScope scope, CommandReceipts receipts) {
        this.db=db; this.scope=scope; this.receipts=receipts;
    }
    @GetMapping List<Map<String,Object>> list(Principal user) {
        return db.queryForList(WorkshopScope.ORDERS + " ORDER BY o.code",user.getName());
    }
    @GetMapping("/{code}") @Transactional(readOnly=true, isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    Map<String,Object> detail(Principal user, @PathVariable String code) {
        var order=scope.order(user.getName(),code);
        order.put("history",db.queryForList("SELECT * FROM order_history WHERE order_code=? ORDER BY version",code));
        return order;
    }
    @PostMapping @Transactional
    public JsonNode create(Principal user, @RequestHeader("Idempotency-Key") UUID key, @RequestBody Draft form) {
        String actor=user.getName();
        scope.role(actor,"PLANNER");
        scope.workshop(actor,form.workshopId());
        if (!identifier(form.code()) || !identifier(form.batch()) || form.quantity()<1 || form.quantity()>1000)
            throw new ResponseStatusException(BAD_REQUEST);
        return receipts.once(actor,"create",key,form,()->{
            int added=db.update("INSERT INTO production_order(code,batch,workshop_id,quantity,state) VALUES (?,?,?,?,'DRAFT') ON CONFLICT DO NOTHING",
                    form.code(),form.batch(),form.workshopId(),form.quantity());
            if (added==0) throw new ResponseStatusException(CONFLICT);
            db.update("INSERT INTO board SELECT ? || '-' || lpad(n::text,4,'0'), ? FROM generate_series(1,?) n",
                    form.batch(), form.code(),form.quantity());
            audit(form.code(),0,"DRAFT",actor);
            return scope.order(actor,form.code());
        });
    }
    private boolean identifier(String value) { return value!=null && value.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,63}"); }
    @PostMapping("/{code}/transitions") @Transactional
    public JsonNode move(Principal user,@PathVariable String code,@RequestHeader("Idempotency-Key") UUID key,@RequestBody Move move) {
        String actor=user.getName();
        scope.role(actor,"PLANNER");
        scope.order(actor,code);
        if (move.version()==null || move.state()==null || !PREVIOUS.containsKey(move.state())) throw new ResponseStatusException(BAD_REQUEST);
        return receipts.once(actor,"transition",key,List.of(code,move),()->{
            int updated=db.update("UPDATE production_order SET state=?,version=version+1 WHERE code=? AND version=? AND state=?",
                    move.state(),code,move.version(),PREVIOUS.get(move.state()));
            if(updated!=1) throw new ResponseStatusException(CONFLICT);
            audit(code,move.version()+1,move.state(),actor);
            return scope.order(actor,code);
        });
    }
    private void audit(String code,int version,String state,String actor) {
        db.update("INSERT INTO order_history(order_code,version,state,actor) VALUES (?,?,?,?)",code,version,state,actor);
    }
}
