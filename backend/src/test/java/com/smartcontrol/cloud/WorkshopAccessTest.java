package com.smartcontrol.cloud;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"smartcontrol.demo-password=test-local-password", "smartcontrol.jwt-secret=phase-one-integration-test-secret-00001"})
@AutoConfigureMockMvc
class WorkshopAccessTest {
    private static final String SCHEMA = "test_" + UUID.randomUUID().toString().replace("-", "");
    @DynamicPropertySource static void isolatedSchema(DynamicPropertyRegistry properties) {
        properties.add("spring.flyway.schemas", () -> SCHEMA);
        properties.add("spring.datasource.hikari.schema", () -> SCHEMA);
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String login(String username) throws Exception {
        var result = mvc.perform(post("/api/auth/login").contentType("application/json").content(
                json.writeValueAsString(Map.of("username", username, "password", "test-local-password"))))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + json.readTree(result.getResponse().getContentAsByteArray()).get("token").asText();
    }
    @Test void anonymousAndExpiredTokensAreRejected() throws Exception {
        mvc.perform(get("/api/devices")).andExpect(status().isUnauthorized());
        String expired = Jwts.builder().issuer("smartcontrol").subject("quality.a")
                .expiration(Date.from(Instant.now().minusSeconds(30)))
                .signWith(Keys.hmacShaKeyFor("phase-one-integration-test-secret-00001".getBytes(StandardCharsets.UTF_8))).compact();
        mvc.perform(get("/api/devices").header("Authorization", "Bearer " + expired)).andExpect(status().isUnauthorized());
    }
    @Test void eachWorkshopSeesOnlyItsDevices() throws Exception {
        String a = login("quality.a");
        mvc.perform(get("/api/me").header("Authorization", a)).andExpect(jsonPath("$.workshops.length()").value(1))
                .andExpect(jsonPath("$.roles[0]").value("质检员"));
        mvc.perform(get("/api/devices").header("Authorization", a)).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("A01"));
        mvc.perform(get("/api/devices/1").header("Authorization", a)).andExpect(status().isOk());
        mvc.perform(get("/api/devices/2").header("Authorization", a)).andExpect(status().isNotFound()).andExpect(content().string(""));
        mvc.perform(get("/api/devices/9999").header("Authorization", a)).andExpect(status().isNotFound()).andExpect(content().string(""));
        mvc.perform(get("/api/devices").header("Authorization", login("quality.b"))).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("B01"));
    }
    @Test void filtersOnlyNarrowAccess() throws Exception {
        String a = login("quality.a");
        mvc.perform(get("/api/devices?workshopId=2").header("Authorization", a)).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/devices?code=B01").header("Authorization", a)).andExpect(content().json("[]"));
    }
    @Test void publicApiDocumentationDescribesProtectedCommands() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.components.securitySchemes.JWT.scheme").value("bearer"))
            .andExpect(jsonPath("$.paths['/api/orders'].post.responses['409']").exists());
        mvc.perform(get("/api/reports/quality")).andExpect(status().isUnauthorized());
    }
    @Test void incorrectPasswordFails() throws Exception {
        mvc.perform(post("/api/auth/login").contentType("application/json").content("{\"username\":\"quality.a\",\"password\":\"incorrect\"}"))
                .andExpect(status().isUnauthorized());
    }
}
