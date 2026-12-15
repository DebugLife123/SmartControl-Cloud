package com.smartcontrol.cloud.production;

import com.fasterxml.jackson.databind.JsonNode;
import java.security.Principal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api")
class QualityController {
    record Inspection(String sn, long deviceId, Boolean passed, String defect, Long priorId) {}
    private final JdbcTemplate db;
    private final WorkshopScope scope;
    private final CommandReceipts receipts;
    QualityController(JdbcTemplate db, WorkshopScope scope, CommandReceipts receipts) {
        this.db=db; this.scope=scope; this.receipts=receipts;
    }
    private Map<String,Object> board(String actor,String sn) {
        return WorkshopScope.one(db.queryForList(WorkshopScope.ORDERS + " AND o.code=(SELECT order_code FROM board WHERE sn=?)",actor,sn));
    }
    @GetMapping("/boards/{sn}") @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> timeline(Principal user,@PathVariable String sn) {
        var order=board(user.getName(),sn);
        order.put("sn",sn);
        order.put("history",db.queryForList("""
            SELECT i.*, d.code AS device,d.station,prev.seq AS prior_seq FROM inspection i
            JOIN device d ON d.id=i.device_id LEFT JOIN inspection prev ON prev.id=i.prior_id
            WHERE i.sn=? ORDER BY i.seq
            """,sn));
        return order;
    }
    @PostMapping("/inspections") @Transactional
    public JsonNode inspect(Principal user,@RequestHeader("Idempotency-Key") UUID key,@RequestBody Inspection form) {
        String actor=user.getName();
        scope.role(actor,"QUALITY");
        var order=board(actor,form.sn());
        if(form.passed()==null || (!form.passed() && (form.defect()==null || form.defect().isBlank())))
            throw new ResponseStatusException(BAD_REQUEST);
        return receipts.once(actor,"inspect",key,form,()->{
            // Share-lock the order through commit so completion cannot race a new inspection.
            String state=db.queryForObject("SELECT state FROM production_order WHERE code=? FOR SHARE",String.class,order.get("code"));
            if(!"RUNNING".equals(state)) throw new ResponseStatusException(CONFLICT);
            db.queryForObject("SELECT sn FROM board WHERE sn=? FOR UPDATE",String.class,form.sn());
            if(!db.queryForObject("SELECT EXISTS(SELECT FROM device WHERE id=? AND workshop_id=?)",Boolean.class,form.deviceId(),order.get("workshop_id")))
                throw new ResponseStatusException(NOT_FOUND);
            int count=db.queryForObject("SELECT count(*) FROM inspection WHERE sn=?",Integer.class,form.sn());
            if((count==0)!=(form.priorId()==null)) throw new ResponseStatusException(CONFLICT);
            if(form.priorId()!=null && !db.queryForObject("SELECT EXISTS(SELECT FROM inspection WHERE sn=? AND id=?)",Boolean.class,form.sn(),form.priorId()))
                throw new ResponseStatusException(CONFLICT);
            return db.queryForMap("""
                INSERT INTO inspection(sn,seq,device_id,inspector,passed,defect,prior_id) VALUES (?,?,?,?,?,?,?)
                RETURNING id,sn,seq,passed
                """,form.sn(),count+1,form.deviceId(),actor,form.passed(),form.passed()?null:form.defect().strip(),form.priorId());
        });
    }
    @GetMapping("/batches/{batch}") @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> batch(Principal user,@PathVariable String batch) {
        var order=WorkshopScope.one(db.queryForList(WorkshopScope.ORDERS+" AND o.batch=?",user.getName(),batch));
        var boards=db.queryForList("""
            SELECT b.sn, first.passed AS initial, last.passed AS final_result FROM board b
            LEFT JOIN inspection first ON first.sn=b.sn AND first.seq=1
            LEFT JOIN LATERAL (SELECT passed FROM inspection i WHERE i.sn=b.sn ORDER BY seq DESC LIMIT 1) last ON true
            WHERE b.order_code=? ORDER BY b.sn
            """,order.get("code"));
        long inspected=boards.stream().filter(row->row.get("initial")!=null).count();
        long passed=boards.stream().filter(row->Boolean.TRUE.equals(row.get("initial"))).count();
        order.put("boards",boards);
        order.put("inspected",inspected);
        order.put("firstPassed",passed);
        order.put("firstPassRate",inspected==0?null:100.0*passed/inspected);
        return order;
    }
}
