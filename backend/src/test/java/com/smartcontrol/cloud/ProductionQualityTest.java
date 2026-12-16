package com.smartcontrol.cloud;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest(properties={"smartcontrol.demo-password=test-password", "smartcontrol.jwt-secret=phase-two-integration-test-secret-00001"})
@AutoConfigureMockMvc
class ProductionQualityTest {
    private static final String SCHEMA="test_"+UUID.randomUUID().toString().replace("-","");
    @DynamicPropertySource static void database(DynamicPropertyRegistry p) {
        p.add("spring.flyway.schemas",()->SCHEMA);
        p.add("spring.datasource.hikari.schema",()->SCHEMA);
    }
    @Autowired MockMvc mvc;
    @Autowired Tokens tokens;
    @Autowired ObjectMapper json;
    @Autowired org.springframework.jdbc.core.JdbcTemplate db;
    String key(){return UUID.randomUUID().toString();}
    MvcResult write(String actor,String url,String key,Object body) throws Exception {
        return mvc.perform(post("/api"+url).header("Authorization","Bearer "+tokens.issue(actor))
                .header("Idempotency-Key",key).contentType("application/json").content(json.writeValueAsBytes(body))).andReturn();
    }
    MvcResult read(String actor,String url) throws Exception {
        return mvc.perform(get("/api"+url).header("Authorization","Bearer "+tokens.issue(actor))).andReturn();
    }
    JsonNode ok(MvcResult r) throws Exception {
        assertEquals(200,status(r)); return json.readTree(r.getResponse().getContentAsByteArray());
    }
    int status(MvcResult r){return r.getResponse().getStatus();}
    String draft() throws Exception {
        String code=key(); ok(write("planner.a","/orders",key(),Map.of("code",code,"batch",code,"workshopId",1,"quantity",1)));return code;
    }
    MvcResult move(String code,String key,int version,String state) throws Exception {
        return write("planner.a","/orders/"+code+"/transitions",key,Map.of("version",version,"state",state));
    }
    String running() throws Exception {
        String code=draft();ok(move(code,key(),0,"RELEASED"));ok(move(code,key(),1,"RUNNING"));return code;
    }
    @Test void missingVersionMustNotReleaseDraft() throws Exception {
        String code=draft();
        assertEquals(400,status(write("planner.a","/orders/"+code+"/transitions",key(),Map.of("state","RELEASED"))));
        assertEquals("DRAFT",ok(read("planner.a","/orders/"+code)).get("state").asText());
    }
    @Test void draftCannotFinishAndEmptyBatchIsUndefined() throws Exception {
        String code=draft();assertEquals(409,status(move(code,key(),0,"DONE")));
        var order=ok(read("planner.a","/orders/"+code));assertEquals(1,order.get("history").size());assertEquals(0,order.get("version").asInt());
        assertTrue(ok(read("supervisor.a","/batches/"+code)).get("firstPassRate").isNull());
        assertEquals(404,status(read("quality.b","/batches/"+code)));
    }
    @Test void twoCompetingCompletionsProduceOneAuditEntry() throws Exception {
        String code=running();
        var ops=ok(read("planner.a","/orders/"+code+"/operations"));
        assertEquals(409,status(move(code,key(),2,"DONE")));
        for(var op:ops){
            var url="/orders/"+code+"/operations/"+op.get("id").asLong()+"/actions";
            String worker=op.get("seq").asInt()==1?"operator.a":"quality.a";
            String replay=key(); var start=Map.of("action","START","version",0);
            assertEquals(ok(write(worker,url,replay,start)),ok(write(worker,url,replay,start)));
            ok(write(worker,url,key(),Map.of("action","COMPLETE","version",1)));
            String sn=code+"-0001";var in=new HashMap<String,Object>(Map.of("sn",sn,"deviceId",1,"passed",true,"operationId",op.get("id").asLong()));
            if(op.get("seq").asInt()==1)ok(write("quality.a","/inspections",key(),in));else{
                var prior=db.queryForObject("SELECT id FROM inspection WHERE sn=? ORDER BY seq DESC LIMIT 1",Long.class,sn);in.put("priorId",prior);ok(write("quality.a","/inspections",key(),in));
            }
            ok(write("quality.a",url,key(),Map.of("action","PASS","version",2)));
        }
        var barrier=new CyclicBarrier(2);var pool=Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> finish=()->{barrier.await(5,TimeUnit.SECONDS);return status(move(code,key(),2,"DONE"));};
            var a=pool.submit(finish);var b=pool.submit(finish);
            var statuses=new ArrayList<>(List.of(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS)));
            Collections.sort(statuses);assertEquals(List.of(200,409),statuses);
            var order=ok(read("planner.a","/orders/"+code));assertEquals(3,order.get("version").asInt());
            assertEquals(4,order.get("history").size());assertEquals("DONE",order.at("/history/3/state").asText());
        } finally {pool.shutdownNow();}
    }
    @Test void defectParetoSeparatesFirstFailureFromFinalAndScopesOperations() throws Exception {
        String code=key();ok(write("planner.a","/orders",key(),Map.of("code",code,"batch",code,"workshopId",1,"quantity",2)));
        ok(move(code,key(),0,"RELEASED"));ok(move(code,key(),1,"RUNNING"));var ops=ok(read("planner.a","/orders/"+code+"/operations"));
        var op=ops.get(0);String pathOp="/orders/"+code+"/operations/"+op.get("id").asLong()+"/actions";
        ok(write("operator.a",pathOp,key(),Map.of("action","START","version",0)));
        ok(write("operator.a",pathOp,key(),Map.of("action","COMPLETE","version",1)));
        for(int n=1;n<=2;n++){
            String sn=code+"-000"+n; long step=op.get("id").asLong();
            var first=ok(write("quality.a","/inspections",key(),Map.of("sn",sn,"passed",false,"defect","F0"+n,"deviceId",1,"operationId",step)));
            if(n==1)ok(write("quality.a","/inspections",key(),Map.of("sn",sn,"passed",true,"priorId",first.get("id").asLong(),"deviceId",1,"operationId",step)));
        }
        String path="/insights?batch="+code;var result=ok(read("supervisor.a",path));var row=result.at("/quality/0");
        assertEquals(0,row.get("first_rate").asInt());assertEquals(50,row.get("final_rate").asInt());assertEquals(1,row.get("defective").asInt());assertEquals(2,result.get("defects").size());
        var cohortDay=db.queryForObject("SELECT business_day::text FROM quality_units WHERE batch=? AND operation='ALL' LIMIT 1",String.class,code);
        db.update("""
            INSERT INTO inspection(sn,seq,device_id,inspector,passed,defect,prior_id,defect_code,operation_id,recorded_at)
            SELECT ?,2,1,'quality.a',false,'F03',id,'F03',?,recorded_at+INTERVAL '1 day'
            FROM inspection WHERE sn=? AND seq=1
            """,code+"-0002",op.get("id").asLong(),code+"-0002");
        var dated=ok(read("supervisor.a",path+"&day="+cohortDay));assertEquals(2,dated.get("defects").size());
        assertEquals(403,status(read("quality.a",path+"&operation=FUNCTION_TEST")));
        var authorized=ok(read("quality.a",path+"&operation=QUALITY_CHECK"));assertTrue(authorized.get("quality").isEmpty());assertTrue(authorized.get("defects").isEmpty());
        assertTrue(ok(read("quality.b",path)).get("quality").isEmpty());
    }
    @Test void routeRevisionsAreAppendOnlyAndReleaseFreezesSelectedVersion() throws Exception {
        var form=Map.of("workshop",1,"code","T-CUSTOM","name","Custom","steps",List.of(Map.of("code","STEP_A","name","A","role","OPERATOR")));
        String id=key();var one=ok(write("admin","/admin/routes",id,form));assertEquals(one,ok(write("admin","/admin/routes",id,form)));
        assertEquals(403,status(write("quality.a","/admin/routes",key(),form)));String order=key();ok(write("planner.a","/orders",key(),Map.of("code",order,"batch",order,"workshopId",1,"quantity",1,"routeId",one.get("id").asLong())));
        ok(move(order,key(),0,"RELEASED"));assertEquals(2,ok(write("plant.manager","/admin/routes",key(),form)).get("version").asInt());assertEquals(one.get("id").asLong(),ok(read("planner.a","/orders/"+order)).get("route_id").asLong());
    }
    @Test void identicalRequestReplaysEvenAfterAnotherTransition() throws Exception {
        String code=draft(),id=key();var first=ok(move(code,id,0,"RELEASED"));ok(move(code,key(),1,"RUNNING"));
        assertEquals(first,ok(move(code,id,0,"RELEASED")));assertEquals(409,status(move(code,id,1,"RUNNING")));
    }
    @Test void sampleBatchKeepsFirstResult() throws Exception {
        var batch=ok(read("supervisor.a","/batches/BATCH-A-001"));assertEquals(9,batch.get("firstPassed").asInt());
        assertEquals(10,batch.get("inspected").asInt());assertEquals(90,batch.get("firstPassRate").asInt());
        var history=ok(read("supervisor.a","/boards/SN-A-010")).get("history");assertEquals(2,history.size());
        assertFalse(history.get(0).get("passed").asBoolean());assertTrue(history.get(1).get("passed").asBoolean());
        assertEquals(history.get(0).get("id"),history.get(1).get("prior_id"));
        assertEquals(404,status(read("quality.b","/boards/SN-A-010")));
    }
    @Test void inspectionRequiresRunningOrderValidDeviceAndRoleAndReplays() throws Exception {
        String code=draft(),sn=code+"-0001";
        var initial=new HashMap<String,Object>(Map.of("sn",sn,"deviceId",1,"passed",false,"defect","F01"));
        assertEquals(409,status(write("quality.a","/inspections",key(),initial)));
        ok(move(code,key(),0,"RELEASED"));ok(move(code,key(),1,"RUNNING"));
        initial.put("deviceId",2);assertEquals(404,status(write("quality.a","/inspections",key(),initial)));initial.put("deviceId",1);
        initial.remove("defect");assertEquals(400,status(write("quality.a","/inspections",key(),initial)));initial.put("defect","F01");
        var first=ok(write("quality.a","/inspections",key(),initial));String id=key();
        var repeat=Map.of("sn",sn,"deviceId",1,"passed",true,"priorId",first.get("id").asLong());
        var second=ok(write("quality.a","/inspections",id,repeat));assertEquals(second,ok(write("quality.a","/inspections",id,repeat)));
        assertEquals(2,ok(read("quality.a","/boards/"+sn)).get("history").size());
        assertEquals(403,status(write("quality.a","/orders/"+code+"/transitions",key(),Map.of("state","DONE","version",2))));
    }
}
