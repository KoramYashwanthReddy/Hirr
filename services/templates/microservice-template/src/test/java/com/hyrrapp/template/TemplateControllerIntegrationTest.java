package com.hyrrapp.template;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.template.dto.CreateTemplateItemRequest;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class TemplateControllerIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired(required = false)
    private ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private String validTokenTenant10;
    private String validTokenTenant20;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        String testSecret = "dGVzdC1zZWNyZXQta2V5LWZvci1oeXJyYXBwLXVuaXQtdGVzdGluZy1wdXJwb3Nlcy0yMDI2";
        byte[] keyBytes = testSecret.getBytes(StandardCharsets.UTF_8);
        byte[] padded = new byte[32];
        System.arraycopy(keyBytes, 0, padded, 0, Math.min(keyBytes.length, 32));
        SecretKey key = Keys.hmacShaKeyFor(padded);

        validTokenTenant10 = "Bearer " + Jwts.builder()
                .subject("candidate@hyrrapp.internal")
                .claims(Map.of(
                        "userId", 101L,
                        "email", "candidate@hyrrapp.internal",
                        "role", "CANDIDATE",
                        "tenantId", 10L
                ))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key)
                .compact();

        validTokenTenant20 = "Bearer " + Jwts.builder()
                .subject("company@hyrrapp.internal")
                .claims(Map.of(
                        "userId", 201L,
                        "email", "company@hyrrapp.internal",
                        "role", "RECRUITER",
                        "tenantId", 20L
                ))
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key)
                .compact();
    }

    @Nested
    @DisplayName("1. Health & Actuator Probes")
    class HealthProbeTests {

        @Test
        @DisplayName("Actuator liveness probe is publicly accessible and returns UP")
        void testLivenessProbe() throws Exception {
            mockMvc.perform(get("/actuator/health/liveness"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("UP")));
        }

        @Test
        @DisplayName("Actuator readiness probe is publicly accessible and returns UP")
        void testReadinessProbe() throws Exception {
            mockMvc.perform(get("/actuator/health/readiness"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("UP")));
        }
    }

    @Nested
    @DisplayName("2. Security & Authentication Controls")
    class SecurityControlsTests {

        @Test
        @DisplayName("Unauthenticated request to protected API yields HTTP 401 Unauthorized")
        void testUnauthenticatedAccessRejected() throws Exception {
            mockMvc.perform(get("/api/v1/template-items"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.success", is(false)));
        }

        @Test
        @DisplayName("Authenticated request with valid JWT succeeds")
        void testAuthenticatedAccessAccepted() throws Exception {
            mockMvc.perform(get("/api/v1/template-items")
                            .header("Authorization", validTokenTenant10))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success", is(true)))
                    .andExpect(jsonPath("$.code", is("SUCCESS")));
        }
    }

    @Nested
    @DisplayName("3. API Contracts & Validation")
    class ApiContractTests {

        @Test
        @DisplayName("Valid create request creates item and returns HTTP 201")
        void testCreateItemValid() throws Exception {
            CreateTemplateItemRequest req = CreateTemplateItemRequest.builder()
                    .name("Engineering Lead")
                    .description("Backend microservices lead role")
                    .build();

            mockMvc.perform(post("/api/v1/template-items")
                            .header("Authorization", validTokenTenant10)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success", is(true)))
                    .andExpect(jsonPath("$.data.name", is("Engineering Lead")))
                    .andExpect(jsonPath("$.data.tenantId", is(10)));
        }

        @Test
        @DisplayName("Invalid create request with blank name fails with HTTP 400 and validation message")
        void testCreateItemValidationFailure() throws Exception {
            CreateTemplateItemRequest req = CreateTemplateItemRequest.builder()
                    .name("")
                    .description("Missing name")
                    .build();

            mockMvc.perform(post("/api/v1/template-items")
                            .header("Authorization", validTokenTenant10)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success", is(false)))
                    .andExpect(jsonPath("$.code", is("VALIDATION_ERROR")))
                    .andExpect(jsonPath("$.data.name").exists());
        }
    }

    @Nested
    @DisplayName("4. Tenant Isolation")
    class TenantIsolationTests {

        @Test
        @DisplayName("Items created by Tenant 10 are not visible to Tenant 20")
        void testTenantDataSegregation() throws Exception {
            // Create item for Tenant 10
            CreateTemplateItemRequest req = CreateTemplateItemRequest.builder()
                    .name("Tenant10 Proprietary Item")
                    .description("Confidential to tenant 10")
                    .build();

            String responseJson = mockMvc.perform(post("/api/v1/template-items")
                            .header("Authorization", validTokenTenant10)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();

            String itemId = objectMapper.readTree(responseJson).get("data").get("id").asText();

            // Tenant 10 can retrieve it
            mockMvc.perform(get("/api/v1/template-items/" + itemId)
                            .header("Authorization", validTokenTenant10))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.id", is(itemId)));

            // Tenant 20 attempting to retrieve it receives HTTP 404 Not Found
            mockMvc.perform(get("/api/v1/template-items/" + itemId)
                            .header("Authorization", validTokenTenant20))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.success", is(false)));
        }
    }
}