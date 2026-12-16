package com.smartcontrol.cloud.knowledge;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"smartcontrol.demo-password=test-password","smartcontrol.jwt-secret=phase-four-integration-test-key-000001"})
@AutoConfigureMockMvc
class KnowledgeTest {
    static final String schema="test_"+UUID.randomUUID().toString().replace("-","");
    @DynamicPropertySource static void properties(DynamicPropertyRegistry p){
        com.smartcontrol.cloud.TestDatabases.configure(p,schema);
    }
    @Autowired JdbcTemplate db;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired RepairAdvice advice;
    @MockitoBean KnowledgeModels models;
    @Autowired VectorDatabase vectors;

    @Test void modelIsolationCitationsAndRepeatImport() throws Exception {
        float[] vector=new float[512];vector[0]=1;
        when(models.embeddingModel()).thenReturn("test");when(models.embed(anyString())).thenReturn(vector);when(models.select(anyString())).thenReturn("1");
        var result=advice.answer("SC-B","TEMPERATURE","循环泵状态？");
        assertEquals("SUPPORTED",result.status());assertEquals("B-COOL",result.citations().get(0).manualId());
        new ManualLibrary(vectors,models,json).ensureIndex();
        assertEquals(3,vectors.jdbc().queryForObject("SELECT count(*) FROM manual_chunk",Integer.class));
        assertEquals("NO_EVIDENCE",advice.answer("SC-X","TEMPERATURE","温度").status());
        when(models.select(anyString())).thenReturn("0");
        assertEquals("NO_EVIDENCE",advice.answer("SC-A","TEMPERATURE","餐补").status());
    }
    String token(String user)throws Exception{
        var r=mvc.perform(post("/api/auth/login").contentType("application/json").content(json.writeValueAsBytes(Map.of("username",user,"password","test-password"))))
            .andExpect(status().isOk()).andReturn();
        return "Bearer "+json.readTree(r.getResponse().getContentAsByteArray()).get("token").asText();
    }
    @Test void scopedLookupPrecedesInferenceAndOfflineRepairStillWorks() throws Exception {
        long alarm=com.smartcontrol.cloud.SqlWrites.insert(db,"INSERT INTO device_alarm(device_id,opened_at,opening_value) SELECT id,now(),75 FROM device WHERE code='A01'");
        long id=com.smartcontrol.cloud.SqlWrites.insert(db,"INSERT INTO repair_ticket(alarm_id,state,assignee) VALUES (?,'WORKING','repair.a')",alarm);
        String path="/api/repairs/"+id;String question="{\"question\":\"温度超限\"}";
        mvc.perform(post(path+"/advice").header("Authorization",token("quality.b")).contentType("application/json").content(question)).andExpect(status().isNotFound());
        verifyNoInteractions(models);
        when(models.embeddingModel()).thenReturn("test");when(models.embed(anyString())).thenThrow(new IllegalStateException("offline"));String auth=token("repair.a");
        mvc.perform(post(path+"/advice").header("Authorization",auth).contentType("application/json").content(question)).andExpect(jsonPath("$.status").value("UNAVAILABLE"));
        mvc.perform(post(path+"/actions").header("Authorization",auth).contentType("application/json").content("{\"action\":\"SUBMIT\",\"version\":0,\"cause\":\"滤网积尘\",\"treatment\":\"清理复测\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.state").value("REVIEW"));
    }
}
