package com.hyrrapp.governance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.governance.dto.CreateAuditLogRequest;
import com.hyrrapp.governance.dto.CreateFeatureFlagRequest;
import com.hyrrapp.governance.dto.FeatureEvaluationRequest;
import com.hyrrapp.governance.dto.UpdatePlatformSettingsRequest;
import com.hyrrapp.governance.repository.GovernanceAuditLogRepository;
import com.hyrrapp.governance.repository.GovernanceFeatureFlagRepository;
import com.hyrrapp.governance.repository.GovernancePlatformSettingsRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = GovernanceServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 40 — Governance, Super Admin, Audit Logs & Feature Flags Integration Tests")
public class Module40GovernanceIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private GovernanceAuditLogRepository auditLogRepository;

    @Autowired
    private GovernanceFeatureFlagRepository featureFlagRepository;

    @Autowired
    private GovernancePlatformSettingsRepository platformSettingsRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private static final String INTERNAL_KEY = "internal-service-secret-key-min-32-chars-long";
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        signingKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        auditLogRepository.deleteAll();
        featureFlagRepository.deleteAll();
        platformSettingsRepository.deleteAll();
    }

    private String generateToken(Long userId, String email, String role, Long companyId) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .claim("companyId", companyId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(signingKey)
                .compact();
    }

    @Test
    @DisplayName("AC-1: Record and Query Audit Logs with Cryptographic Chaining")
    void testRecordAndQueryAuditLogsWithChaining() throws Exception {
        String adminToken = generateToken(100L, "admin@hyrrapp.com", "ADMIN", 1L);

        // 1. Record first audit event
        CreateAuditLogRequest log1 = CreateAuditLogRequest.builder()
                .actorEmail("admin@hyrrapp.com")
                .action("LOGIN")
                .category("AUTH")
                .outcome("SUCCESS")
                .severity("INFO")
                .details("Admin logged into governance dashboard")
                .build();

        mockMvc.perform(post("/api/v1/audit/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(log1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.integrityHash").isNotEmpty())
                .andExpect(jsonPath("$.previousHash").value("GENESIS_BLOCK"));

        // 2. Record second audit event
        CreateAuditLogRequest log2 = CreateAuditLogRequest.builder()
                .actorEmail("admin@hyrrapp.com")
                .action("SECURITY_POLICY_UPDATE")
                .category("SECURITY")
                .outcome("SUCCESS")
                .severity("CRITICAL")
                .details("Updated session timeout")
                .build();

        mockMvc.perform(post("/api/v1/audit/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(log2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.integrityHash").isNotEmpty())
                .andExpect(jsonPath("$.previousHash").value(not("GENESIS_BLOCK")));

        // 3. Query audit logs with pagination
        mockMvc.perform(get("/api/v1/audit/events")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("AC-2: Cryptographic Chain Integrity Check Verification Endpoint")
    void testAuditIntegrityCheckEndpoint() throws Exception {
        String adminToken = generateToken(100L, "admin@hyrrapp.com", "ADMIN", 1L);

        // Seed 1 log
        CreateAuditLogRequest log1 = CreateAuditLogRequest.builder()
                .actorEmail("admin@hyrrapp.com")
                .action("USER_ROLE_UPDATE")
                .outcome("SUCCESS")
                .severity("INFO")
                .build();
        mockMvc.perform(post("/api/v1/audit/events")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(log1)));

        mockMvc.perform(get("/api/v1/audit/events/integrity-check")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chainValid").value(true))
                .andExpect(jsonPath("$.tamperedRecordsCount").value(0))
                .andExpect(jsonPath("$.validRecordsCount").value(1));
    }

    @Test
    @DisplayName("AC-3: Audit Stats and CSV Export")
    void testAuditStatsAndExportCsvEndpoint() throws Exception {
        String adminToken = generateToken(100L, "admin@hyrrapp.com", "ADMIN", 1L);

        CreateAuditLogRequest log1 = CreateAuditLogRequest.builder()
                .actorEmail("admin@hyrrapp.com")
                .action("DATA_EXPORT")
                .outcome("SUCCESS")
                .severity("INFO")
                .build();
        mockMvc.perform(post("/api/v1/audit/events")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(log1)));

        // Stats
        mockMvc.perform(get("/api/v1/audit/events/stats")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEvents").value(1))
                .andExpect(jsonPath("$.integrityChainValid").value(true));

        // CSV Export
        mockMvc.perform(get("/api/v1/audit/events/export")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(content().string(containsString("DATA_EXPORT")));
    }

    @Test
    @DisplayName("AC-4: Feature Flag Full Lifecycle (Create, Query, Toggle, Rollout, Evaluate, Archive)")
    void testFeatureFlagFullLifecycle() throws Exception {
        String adminToken = generateToken(100L, "admin@hyrrapp.com", "ADMIN", 1L);

        // 1. Create flag
        CreateFeatureFlagRequest createReq = CreateFeatureFlagRequest.builder()
                .name("AI Candidate Matcher V2")
                .flagKey("features.ai-matching-v2")
                .category("Search & AI")
                .description("Next generation neural candidate matching engine")
                .enabled(false)
                .status("DISABLED")
                .rolloutPercentage(0)
                .build();

        mockMvc.perform(post("/api/v1/admin/feature-flags")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.flagKey").value("features.ai-matching-v2"))
                .andExpect(jsonPath("$.enabled").value(false));

        // 2. Query flag by key
        mockMvc.perform(get("/api/v1/admin/feature-flags/features.ai-matching-v2")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("AI Candidate Matcher V2"));

        // 3. Toggle flag to enabled
        mockMvc.perform(patch("/api/v1/admin/feature-flags/features.ai-matching-v2/toggle")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("enabled", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 4. Update rollout percentage to 50%
        mockMvc.perform(patch("/api/v1/admin/feature-flags/features.ai-matching-v2/rollout")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("percentage", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rolloutPercentage").value(50))
                .andExpect(jsonPath("$.status").value("PILOT"));

        // 5. Evaluate feature for user
        FeatureEvaluationRequest evalReq = FeatureEvaluationRequest.builder()
                .flagKey("features.ai-matching-v2")
                .userId("user-999")
                .build();

        mockMvc.perform(post("/api/v1/features/evaluate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(evalReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flagKey").value("features.ai-matching-v2"))
                .andExpect(jsonPath("$.reason", anyOf(equalTo("ROLLOUT_MATCH"), equalTo("ROLLOUT_MISMATCH"))));

        // 6. Archive flag
        mockMvc.perform(delete("/api/v1/admin/feature-flags/features.ai-matching-v2")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.enabled").value(false));
    }

    @Test
    @DisplayName("AC-5: Platform Governance Settings RBAC Enforcement")
    void testPlatformSettingsRbac() throws Exception {
        String adminToken = generateToken(100L, "admin@hyrrapp.com", "ADMIN", 1L);
        String superAdminToken = generateToken(1L, "superadmin@hyrrapp.com", "SUPER_ADMIN", 1L);

        // Both ADMIN and SUPER_ADMIN can GET settings
        mockMvc.perform(get("/api/v1/admin/platform/settings")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platformName").value("HirrApp"));

        // Ordinary ADMIN cannot PUT platform settings -> 403 Forbidden
        UpdatePlatformSettingsRequest updateReq = UpdatePlatformSettingsRequest.builder()
                .platformName("HirrApp Enterprise")
                .maintenanceMode(true)
                .build();

        mockMvc.perform(put("/api/v1/admin/platform/settings")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());

        // SUPER_ADMIN can PUT platform settings -> 200 OK
        mockMvc.perform(put("/api/v1/admin/platform/settings")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platformName").value("HirrApp Enterprise"))
                .andExpect(jsonPath("$.maintenanceMode").value(true));
    }

    @Test
    @DisplayName("AC-6: System Health Endpoint Operational Visibility")
    void testSystemHealthEndpoint() throws Exception {
        String adminToken = generateToken(100L, "admin@hyrrapp.com", "ADMIN", 1L);

        mockMvc.perform(get("/api/v1/admin/system-health")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.version").value("1.0.0-MODULE-40"))
                .andExpect(jsonPath("$.components.database").value("UP"))
                .andExpect(jsonPath("$.memoryStats").exists());
    }

    @Test
    @DisplayName("AC-7: Candidate Role Denied on Governance Endpoints (403 Forbidden)")
    void testCandidateAccessDenied() throws Exception {
        String candidateToken = generateToken(200L, "candidate@gmail.com", "CANDIDATE", null);

        mockMvc.perform(get("/api/v1/audit/events")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/feature-flags")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/platform/settings")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("AC-8: Internal Service Authorized via X-Internal-Service-Key")
    void testInternalServiceAccess() throws Exception {
        CreateAuditLogRequest internalLog = CreateAuditLogRequest.builder()
                .actorEmail("internal-social-service@hyrrapp.com")
                .action("POST_FLAGGED")
                .category("MODERATION")
                .outcome("SUCCESS")
                .severity("WARNING")
                .details("Inappropriate content detected and hidden")
                .build();

        mockMvc.perform(post("/internal/v1/governance/audit")
                        .header("X-Internal-Service-Key", INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(internalLog)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.integrityHash").isNotEmpty());

        mockMvc.perform(get("/internal/v1/governance/features/active")
                        .header("X-Internal-Service-Key", INTERNAL_KEY))
                .andExpect(status().isOk());
    }
}
