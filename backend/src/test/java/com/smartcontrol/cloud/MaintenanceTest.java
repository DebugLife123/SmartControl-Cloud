package com.smartcontrol.cloud;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcontrol.cloud.maintenance.TelemetryService;
import com.smartcontrol.cloud.maintenance.TelemetryService.Reading;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"smartcontrol.demo-password=test-password","smartcontrol.jwt-secret=phase-three-integration-test-key-00001"})
@AutoConfigureMockMvc
class MaintenanceTest {
    static final String SCHEMA="test_"+UUID.randomUUID().toString().replace("-","");
    @DynamicPropertySource static void database(DynamicPropertyRegistry p){
        com.smartcontrol.cloud.TestDatabases.configure(p,SCHEMA);
    }
    @Autowired TelemetryService service;
    @Autowired com.smartcontrol.cloud.maintenance.DispatchService dispatch;
    void deliver(){db.queryForList("SELECT event_id FROM outbox_event WHERE status<>'DONE'",String.class).stream().map(UUID::fromString).forEach(dispatch::consume);}
    @Autowired JdbcTemplate db;
    @Autowired Tokens tokens;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    String code,topic;
    long device;
    @BeforeEach void setup(){
        code="T-"+UUID.randomUUID();
        topic="factory/1/devices/"+code+"/telemetry";
        device=com.smartcontrol.cloud.SqlWrites.insert(db,"INSERT INTO device(code,name,workshop_id,station,team_id) VALUES (?,'测试台',1,'工位',11)",code);
    }
    Reading reading(int seq,int celsius){return new Reading(UUID.randomUUID(),code,seq,Instant.parse("2026-12-15T01:08:00Z").plusSeconds(seq),BigDecimal.valueOf(celsius));}
    int count(String sql){return db.queryForObject(sql,Integer.class,device);}
    long ticket(){deliver();return db.queryForObject("SELECT t.id FROM repair_ticket t JOIN device_alarm a ON a.id=t.alarm_id WHERE device_id=?",Long.class,device);}
    @Test void duplicatesLateRecoveryAndReopen(){
        for(int i=1;i<10;i++)service.accept(topic,reading(i,75));
        var tenth=reading(10,75);service.accept(topic,tenth);service.accept(topic,tenth);service.accept(topic,reading(4,65));
        assertEquals(10,count("SELECT sample_count FROM device_alarm WHERE device_id=? AND recovered_at IS NULL"));
        assertEquals(11,count("SELECT count(*) FROM telemetry_event WHERE device_id=?"));
        assertEquals(1,count("SELECT count(*) FROM telemetry_event WHERE device_id=? AND late"));
        service.accept(topic,reading(11,70));service.accept(topic,reading(12,76));
        assertEquals(1,count("SELECT count(*) FROM device_alarm WHERE device_id=? AND recovered_at IS NOT NULL"));
        assertEquals(1,count("SELECT count(*) FROM device_alarm WHERE device_id=? AND recovered_at IS NULL"));
        deliver(); assertEquals(2,count("SELECT count(*) FROM repair_ticket t JOIN device_alarm a ON a.id=t.alarm_id WHERE device_id=?"));
    }
    @Test void unavailableBrokerAndLostAckCreateOnlyOneTicket() {
        service.accept(topic,reading(1,75));
        var event=db.queryForObject("SELECT e.event_id FROM outbox_event e JOIN device_alarm a ON a.id=e.aggregate_id WHERE a.device_id=?",String.class,device);
        for(int i=0;i<8;i++){
            db.update("UPDATE outbox_event SET next_attempt_at=now() WHERE event_id=?",event);
            assertTrue(dispatch.publishOne(id->{throw new java.io.IOException("unavailable");}));
        }
        assertEquals("DEAD",db.queryForObject("SELECT status FROM outbox_event WHERE event_id=?",String.class,event));
        assertEquals(8,db.queryForObject("SELECT attempts FROM outbox_event WHERE event_id=?",Integer.class,event));
        assertEquals(8,db.queryForObject("SELECT failures FROM outbox_event WHERE event_id=?",Integer.class,event));
        assertEquals(0,count("SELECT count(*) FROM repair_ticket t JOIN device_alarm a ON a.id=t.alarm_id WHERE device_id=?"));
        try {
            mvc.perform(post("/api/admin/outbox/"+event+"/replay").header("Authorization","Bearer "+tokens.issue("operator.a"))).andExpect(status().isForbidden());
            mvc.perform(post("/api/admin/outbox/"+event+"/replay").header("Authorization","Bearer "+tokens.issue("admin"))).andExpect(status().isOk());
        } catch(Exception ex){throw new AssertionError(ex);}
        assertTrue(dispatch.publishOne(id->assertEquals(event,id.toString())));
        dispatch.consume(UUID.fromString(event));dispatch.consume(UUID.fromString(event));
        assertEquals(1,count("SELECT count(*) FROM repair_ticket t JOIN device_alarm a ON a.id=t.alarm_id WHERE device_id=?"));
    }
    @Test void invalidFactoryIsRejected(){
        assertThrows(IllegalArgumentException.class,()->service.accept(topic.replace("factory/1/","factory/2/"),reading(1,75)));
        assertEquals(0,count("SELECT count(*) FROM telemetry_event WHERE device_id=?"));
    }
    void act(long ticket,String actor,String action,int version,int expected) throws Exception {
        mvc.perform(post("/api/repairs/"+ticket+"/actions").header("Authorization","Bearer "+tokens.issue(actor))
            .contentType("application/json").content(json.writeValueAsBytes(Map.of("action",action,"version",version,"cause","滤网积尘","treatment","清理并复测","note","复测记录"))))
            .andExpect(status().is(expected));
    }
    private com.fasterxml.jackson.databind.JsonNode report(String actor) throws Exception {
        var response = mvc.perform(get("/api/reports/quality").header("Authorization","Bearer "+tokens.issue(actor)))
            .andExpect(status().isOk()).andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray());
    }
    @Test void dashboardCountsOnlyOpenTicketsInsideWorkshop() throws Exception {
        int initial = report("repair.a").at("/workshops/0/openTickets").intValue();
        service.accept(topic,reading(1,75));
        deliver(); var snapshot = report("repair.a");
        assertEquals(initial+1,snapshot.at("/workshops/0/openTickets").intValue());
        assertEquals(90,snapshot.at("/batches/0/firstPassRate").intValue());
        var other = report("quality.b");
        assertTrue(other.get("batches").isEmpty());
        assertEquals(1,other.get("workshops").size());
        assertEquals(2,other.at("/workshops/0/id").intValue());
        assertEquals(0,other.at("/workshops/0/openTickets").intValue());
        long id=ticket();
        act(id,"repair.a","CLAIM",0,200);
        act(id,"repair.a","SUBMIT",1,200);
        assertEquals(initial+1,report("repair.a").at("/workshops/0/openTickets").intValue());
        act(id,"supervisor.a","APPROVE",2,200);
        assertEquals(initial,report("repair.a").at("/workshops/0/openTickets").intValue());
    }
    @Test void repairReviewOwnershipScopeAndAudit() throws Exception {
        service.accept(topic,reading(1,75));long id=ticket();service.accept(topic,reading(2,70));
        mvc.perform(get("/api/repairs/"+id).header("Authorization","Bearer "+tokens.issue("quality.b"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/alarms").param("device",code).header("Authorization","Bearer "+tokens.issue("quality.b"))).andExpect(content().json("[]"));
        act(id,"repair.a","CLAIM",0,200);act(id,"repair.a","CLAIM",0,409);act(id,"repair.a","SUBMIT",1,200);
        act(id,"repair.a","APPROVE",2,403);act(id,"supervisor.a","RETURN",2,200);act(id,"repair.a","SUBMIT",3,200);act(id,"supervisor.a","APPROVE",4,200);
        mvc.perform(get("/api/repairs/"+id).header("Authorization","Bearer "+tokens.issue("supervisor.a")))
            .andExpect(jsonPath("$.state").value("CLOSED")).andExpect(jsonPath("$.closed_at").isNotEmpty())
            .andExpect(jsonPath("$.recovered_at").isNotEmpty()).andExpect(jsonPath("$.history.length()").value(6))
            .andExpect(jsonPath("$.history[3].actor").value("supervisor.a"));
    }
}
