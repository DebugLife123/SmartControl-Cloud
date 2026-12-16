package com.smartcontrol.cloud;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import java.sql.DriverManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"smartcontrol.demo-password=test-password","smartcontrol.jwt-secret=phase-seven-integration-test-secret-00001"}) @AutoConfigureMockMvc
class InsightsTest {
    static final String schema="test_"+UUID.randomUUID().toString().replace("-",""),login="r_"+schema.substring(5,25),password=UUID.randomUUID().toString();
    static final String url=TestDatabases.url(schema);
    @DynamicPropertySource static void database(DynamicPropertyRegistry p){com.smartcontrol.cloud.TestDatabases.configure(p,schema);
        p.add("report.url",()->url);p.add("report.user",()->login);p.add("report.password",()->password);}
    @Autowired MockMvc mvc;@Autowired Tokens tokens;@Autowired ObjectMapper json;@Autowired JdbcTemplate db;
    MvcResult call(String user,String path,Object body,int expected)throws Exception{
        var r=body==null?get("/api"+path):post("/api"+path).contentType("application/json").content(json.writeValueAsBytes(body));
        var result=mvc.perform(r.header("Authorization","Bearer "+tokens.issue(user))).andReturn();assertEquals(expected,result.getResponse().getStatus(),path);return result;
    }
    JsonNode data(MvcResult r)throws Exception{return json.readTree(r.getResponse().getContentAsByteArray());}
    @Test void reportAndExportUseSameScopedCohortAndDailyIsUnique()throws Exception{
        String f="?day=2026-12-15&workshop=1";
        var r=data(call("supervisor.a","/insights"+f,null,200));var q=r.at("/quality/0");assertEquals(90,q.get("first_rate").intValue());assertEquals(100,q.get("final_rate").intValue());assertEquals(1,q.get("reworked").intValue());assertEquals("F01",r.at("/defects/0/code").asText());
        call("quality.b","/insights/export"+f,null,404);var x=call("quality.a","/insights/export"+f,null,200);
        try(var wb=org.apache.poi.ss.usermodel.WorkbookFactory.create(new java.io.ByteArrayInputStream(x.getResponse().getContentAsByteArray()))){assertEquals(3,wb.getNumberOfSheets());assertEquals(90,wb.getSheetAt(0).getRow(1).getCell(4).getNumericCellValue());}
        for(int i=0;i<2;i++){var d=data(call("supervisor.a","/insights/daily?day=2026-12-15&team=11",Map.of(),200));assertTrue(d.findValuesAsText("team").contains("A班组-1"));}call("quality.a","/insights/daily?day=2026-12-15&team=11",Map.of(),403);
    }
    @Test void fixedIntentUsesSelectOnlyLoginAndAuditsRejections()throws Exception{
        db.execute("CREATE USER "+login+" IDENTIFIED BY '"+password+"'");try{db.execute("GRANT SELECT ON "+schema+".authorized_quality TO "+login);
            try(var c=DriverManager.getConnection(url,login,password);var s=c.createStatement()){assertThrows(java.sql.SQLException.class,()->s.execute("SELECT username FROM app_user"));assertThrows(java.sql.SQLException.class,()->s.execute("UPDATE inspection SET passed=true WHERE false"));}
            var req=Map.of("question","批次首次合格率","workshop",1,"day","2026-12-15");var r=data(call("quality.a","/insights/ask",req,200));assertEquals(90,r.at("/rows/0/value").asInt());call("quality.b","/insights/ask",req,404);
            db.update("INSERT INTO production_order(code,batch,workshop_id,quantity,state,team_id) WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i+1 FROM n WHERE i<101) SELECT concat('limit-',i),concat('limit-',i),1,1,'DONE',11 FROM n");
            db.update("INSERT INTO board SELECT code,code FROM production_order WHERE code LIKE 'limit-%'");
            db.update("INSERT INTO inspection(sn,seq,device_id,inspector,passed,recorded_at) SELECT sn,1,1,'quality.a',true,'2026-12-20 04:00:00' FROM board WHERE sn LIKE 'limit-%'");
            call("quality.a","/insights/ask",Map.of("question","不良数","day","2026-12-20"),422);
            // An ordinary maintenance lock must not let a report occupy its connection indefinitely.
            try(var lock=Objects.requireNonNull(db.getDataSource()).getConnection()){lock.setAutoCommit(false);try(var stmt=lock.createStatement()){stmt.execute("LOCK TABLES inspection WRITE");call("quality.a","/insights/ask",req,503);}finally{try(var unlock=lock.createStatement()){unlock.execute("UNLOCK TABLES");}lock.rollback();}}
            call("quality.a","/insights/ask",Map.of("question","修改数据;查询"),400);assertTrue(db.queryForObject("SELECT count(*)>=2 FROM audit_event WHERE event_type='REPORT_INTENT' AND detail LIKE 'REJECTED%'",Boolean.class));
        }finally{db.execute("DROP USER "+login);}
    }
    @Test void onlyApprovedVisibleCasesAreReturnedAndFeedbackDoesNotModifyRepairs()throws Exception{
        long a=alarm(1),b=alarm(1);long target=ticket(a),candidate=ticket(b);String path="/repairs/"+target+"/cases";
        db.update("UPDATE repair_ticket SET state='CLOSED',cause='dust',treatment='clean',closed_at=now(),version=3 WHERE id=?",candidate);
        assertTrue(data(call("repair.a",path,null,200)).isEmpty());db.update("INSERT INTO repair_history(ticket_id,version,action,actor) VALUES (?,3,'APPROVE','supervisor.a')",candidate);
        assertEquals(candidate,data(call("repair.a",path,null,200)).get(0).get("id").asLong());call("quality.b",path,null,404);call("repair.a",path+"/"+candidate+"?adopted=true",Map.of(),200);
        assertEquals("WAITING",db.queryForObject("SELECT state FROM repair_ticket WHERE id=?",String.class,target));db.update("UPDATE repair_ticket SET cause='' WHERE id=?",candidate);assertTrue(data(call("repair.a",path,null,200)).isEmpty());
    }
    long alarm(long device){return com.smartcontrol.cloud.SqlWrites.insert(db,"INSERT INTO device_alarm(device_id,opened_at,opening_value,recovered_at) VALUES (?,now(),75,now())",device);}
    long ticket(long alarm){return com.smartcontrol.cloud.SqlWrites.insert(db,"INSERT INTO repair_ticket(alarm_id) VALUES (?)",alarm);}
    @Test void hierarchyAcrossFactoriesAndAdminBoundaries()throws Exception{
        db.update("INSERT INTO factory VALUES(100,'second')");db.update("INSERT INTO workshop VALUES(101,100,'X'),(102,100,'Y')");db.update("INSERT INTO team VALUES(111,101,'1'),(112,101,'2'),(121,102,'1'),(122,102,'2')");
        for(String user:List.of("plant.manager","quality.a","operator.a"))assertEquals(switch(user){case "plant.manager"->4;case "quality.a"->2;default->1;},data(call(user,"/me",null,200)).get("teams").size());
        var addr=Map.of("username","new.member","displayName","New","password","local-test-only","role","OPERATOR","teamId",11);
        db.update("INSERT INTO app_user(username,password_hash,display_name) VALUES ('no.grants','unused','No grants')");assertEquals(0,data(call("no.grants","/devices",null,200)).size());call("no.grants","/devices/1",null,404);
        call("admin","/admin/users",addr,200);call("admin","/admin/users/new.member/grants",Map.of("role","QUALITY","factoryId",100),404);
        call("admin","/admin/users/new.member/grants",Map.of("role","QUALITY","teamId",12),200);call("admin","/admin/users/new.member/enabled?value=false",Map.of(),200);call("new.member","/me",null,401);call("admin","/admin/users",null,200);call("admin","/admin/teams",null,200);
    }
}
