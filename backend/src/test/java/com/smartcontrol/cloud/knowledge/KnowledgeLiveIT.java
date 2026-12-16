package com.smartcontrol.cloud.knowledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.junit.jupiter.api.Assertions.assertEquals;

// Explicit run: mvn -Dtest=KnowledgeLiveIT test
@SpringBootTest
class KnowledgeLiveIT {
    static final String schema="test_"+UUID.randomUUID().toString().replace("-","");
    @DynamicPropertySource static void properties(DynamicPropertyRegistry p){
        com.smartcontrol.cloud.TestDatabases.configure(p,schema);
    }
    @org.springframework.beans.factory.annotation.Value("${SCC_AI_MODEL:${AI_MODEL:}}") String chatModel;
    @Autowired KnowledgeModels models;
    @Autowired RepairAdvice advice;
    @Autowired ObjectMapper json;
    @Test void evaluate() throws Exception {
        JsonNode questions=json.readTree(Path.of("../knowledge/evaluation/questions.json").toFile());
        int hits=0;List<Map<String,String>> results=new ArrayList<>();
        for(JsonNode q:questions){
            String expected=q.get("expected").asText();var result=advice.answer(q.get("model").asText(),q.get("alarm").asText(),q.get("question").asText());
            String actual=result.citations().isEmpty()?result.status():result.citations().get(0).manualId();
            if(actual.equals(expected))hits++;
            results.add(Map.of("question",q.get("question").asText(),"expected",expected,"actual",actual));
        }
        json.writerWithDefaultPrettyPrinter().writeValue(Path.of("target/knowledge-live.json").toFile(),Map.of("hits",hits,"total",questions.size(),"rows",results,"embedding",models.embeddingModel(),"chat",chatModel));
        assertEquals(questions.size(),hits);
    }
}
