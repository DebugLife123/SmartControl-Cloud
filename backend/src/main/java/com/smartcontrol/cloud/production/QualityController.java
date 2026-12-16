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
    record Inspection(String sn, long deviceId, Boolean passed, String defect, Long priorId, Long operationId) {}
    private final JdbcTemplate db;
    private final WorkshopScope scope;
    private final CommandReceipts receipts;
    QualityController(JdbcTemplate db, WorkshopScope scope, CommandReceipts receipts, DefectDictionary dictionary) {
        this.dictionary=dictionary; this.db=db; this.scope=scope; this.receipts=receipts;
    }
    @GetMapping("/defects") List<DefectEntry> defects(){return dictionary.enabled();}
    private final DefectDictionary dictionary;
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
            if(!db.queryForObject("SELECT EXISTS(SELECT 1 FROM device WHERE id=? AND team_id=?)",Boolean.class,form.deviceId(),order.get("team_id")))
                throw new ResponseStatusException(NOT_FOUND);
            int count=db.queryForObject("SELECT count(*) FROM inspection WHERE sn=?",Integer.class,form.sn());
            if((count==0)!=(form.priorId()==null)) throw new ResponseStatusException(CONFLICT);
            if(form.priorId()!=null && !db.queryForObject("SELECT EXISTS(SELECT 1 FROM inspection WHERE sn=? AND id=?)",Boolean.class,form.sn(),form.priorId()))
                throw new ResponseStatusException(CONFLICT);
            String defect=form.passed()?null:form.defect().strip();
            if(defect!=null && !dictionary.allowed(defect)) throw new ResponseStatusException(BAD_REQUEST,"未知或停用的缺陷码");
            Long operation=form.operationId();
            if(operation!=null){
                var stage=db.queryForList("SELECT state FROM order_operation WHERE order_code=? AND id=? FOR SHARE",order.get("code"),operation);
                if(stage.isEmpty())throw new ResponseStatusException(NOT_FOUND);
                if(!"WAITING_INSPECTION".equals(stage.get(0).get("state")))throw new ResponseStatusException(CONFLICT,"工序尚未进入待检");
            }
            long inspectionId=com.smartcontrol.cloud.SqlWrites.insert(db,"""
                INSERT INTO inspection(sn,seq,device_id,inspector,passed,defect,prior_id,defect_code,operation_id) VALUES (?,?,?,?,?,?,?,?,?)
                """,form.sn(),count+1,form.deviceId(),actor,form.passed(),defect,form.priorId(),defect,operation);
            return db.queryForMap("SELECT id,sn,seq,passed FROM inspection WHERE id=?",inspectionId);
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
        order.put("boards",boards);
        order.putAll(db.queryForMap("SELECT inspected, first_passed AS firstPassed, first_pass_rate AS firstPassRate FROM batch_first_pass WHERE code=?",order.get("code")));
        return order;
    }
}
