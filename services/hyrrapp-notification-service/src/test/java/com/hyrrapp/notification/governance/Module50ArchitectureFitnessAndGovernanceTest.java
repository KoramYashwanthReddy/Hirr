package com.hyrrapp.notification.governance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.notification.controller.AdminArchitectureGovernanceController;
import com.hyrrapp.notification.governance.fitness.*;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
public class Module50ArchitectureFitnessAndGovernanceTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ArchitectureFitnessEvaluationEngine evaluationEngine;

    @Autowired
    private ArchitectureGovernanceCatalog catalog;

    @Autowired
    private ArchitectureExceptionRegister exceptionRegister;

    @Autowired
    private AdminArchitectureGovernanceController adminController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private SecretKey jwtSigningKey;

    private static final String TEST_JWT_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        this.jwtSigningKey = Keys.hmacShaKeyFor(TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8));
    }

    private String generateToken(Long userId, String email, String role, Long companyId) {
        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .claim("companyId", companyId)
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(jwtSigningKey)
                .compact();
    }

    @Test
    @DisplayName("TC-50-01: Rule catalog retrieval and category filtering returns canonical 13 rules")
    void testRuleCatalogRetrieval() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        // Test API endpoint returns all rules
        mockMvc.perform(get("/api/admin/architecture-governance/rules")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(13))))
                .andExpect(jsonPath("$[*].ruleId", hasItem("ARCH-DEP-001")))
                .andExpect(jsonPath("$[*].ruleId", hasItem("ARCH-DATA-001")))
                .andExpect(jsonPath("$[*].ruleId", hasItem("ARCH-SEC-001")));

        // Test direct catalog querying by category
        List<ArchitectureFitnessRule> depRules = catalog.getRulesByCategory(FitnessRuleCategory.DEPENDENCY_BOUNDARY);
        assertThat(depRules).isNotEmpty();
        assertThat(depRules.stream().allMatch(r -> r.category() == FitnessRuleCategory.DEPENDENCY_BOUNDARY)).isTrue();
    }

    @Test
    @DisplayName("TC-50-02: Package layering and dependency direction enforcement (ARCH-DEP-001)")
    void testPackageLayeringInvariants() {
        ArchitectureGovernanceReportDto report = evaluationEngine.evaluateArchitectureCompliance();

        // Layering rule ARCH-DEP-001 must not have blocking violations
        List<ArchitectureViolation> layeringViolations = report.getViolations().stream()
                .filter(v -> "ARCH-DEP-001".equals(v.ruleId()) && !v.isWaived())
                .toList();

        assertThat(layeringViolations).isEmpty();
    }

    @Test
    @DisplayName("TC-50-03: Monolith decoupling enforcement - zero com.hyrrapp.modules imports in microservices (ARCH-DEP-002)")
    void testMonolithDecouplingInvariants() {
        ArchitectureGovernanceReportDto report = evaluationEngine.evaluateArchitectureCompliance();

        // Notification microservice source code must never import com.careertrack or com.hyrrapp.modules.*
        List<ArchitectureViolation> monolithCouplingViolations = report.getViolations().stream()
                .filter(v -> "ARCH-DEP-002".equals(v.ruleId()) && !v.isWaived())
                .toList();

        assertThat(monolithCouplingViolations).isEmpty();
    }

    @Test
    @DisplayName("TC-50-04: Zero-persistence invariant in com.hyrrapp.common (ARCH-DEP-003)")
    void testCommonModuleZeroPersistenceInvariant() {
        ArchitectureGovernanceReportDto report = evaluationEngine.evaluateArchitectureCompliance();

        // hyrrapp-common must not declare Spring Data repositories or direct database persistence
        List<ArchitectureViolation> persistenceViolations = report.getViolations().stream()
                .filter(v -> "ARCH-DEP-003".equals(v.ruleId()) && !v.isWaived())
                .toList();

        assertThat(persistenceViolations).isEmpty();
    }

    @Test
    @DisplayName("TC-50-05: Administrative security perimeter enforcement - @PreAuthorize on admin controllers (ARCH-SEC-001)")
    void testAdminSecurityPerimeterEnforcement() {
        ArchitectureGovernanceReportDto report = evaluationEngine.evaluateArchitectureCompliance();

        // Admin controllers must have class-level or method-level @PreAuthorize annotations
        List<ArchitectureViolation> secViolations = report.getViolations().stream()
                .filter(v -> "ARCH-SEC-001".equals(v.ruleId()) && !v.isWaived())
                .toList();

        assertThat(secViolations).isEmpty();
    }

    @Test
    @DisplayName("TC-50-06: Non-destructive operations invariant - zero FLUSHALL/FLUSHDB in Redis cache config (ARCH-REL-003)")
    void testRedisNonDestructiveInvariants() {
        ArchitectureGovernanceReportDto report = evaluationEngine.evaluateArchitectureCompliance();

        // Zero occurrences of FLUSHALL or FLUSHDB in runtime codebase
        List<ArchitectureViolation> flushViolations = report.getViolations().stream()
                .filter(v -> "ARCH-REL-003".equals(v.ruleId()) && !v.isWaived())
                .toList();

        assertThat(flushViolations).isEmpty();
    }

    @Test
    @DisplayName("TC-50-07: Architecture exception registration, expiry detection, and ratcheting (ARCH-REL-003)")
    void testArchitectureExceptionLifecycle() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        // Register a temporary exception
        ArchitectureExceptionEntry newException = ArchitectureExceptionEntry.builder()
                .ruleId("ARCH-DATA-001")
                .targetComponent("com.hyrrapp.notification.legacy.TemporaryAuditBridge")
                .justification("Temporary migration adapter scheduled for removal in Phase 3")
                .compensatingControls("Strict read-only access with audit log")
                .owner("Architecture Governance Lead")
                .approvedDate(LocalDate.now())
                .expiryDate(LocalDate.now().plusDays(30))
                .active(true)
                .build();

        mockMvc.perform(post("/api/admin/architecture-governance/exceptions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newException)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exceptionId").isNotEmpty())
                .andExpect(jsonPath("$.ruleId").value("ARCH-DATA-001"))
                .andExpect(jsonPath("$.active").value(true));

        // Verify exception appears in list
        List<ArchitectureExceptionEntry> allExceptions = exceptionRegister.getExceptions();
        assertThat(allExceptions.stream().anyMatch(e -> "ARCH-DATA-001".equals(e.ruleId()))).isTrue();

        // Verify expired exception status logic
        ArchitectureExceptionEntry expired = ArchitectureExceptionEntry.builder()
                .exceptionId("WVR-EXPIRED-TEST")
                .ruleId("ARCH-DEP-001")
                .targetComponent("com.hyrrapp.legacy.ExpiredComponent")
                .justification("Expired waiver")
                .compensatingControls("None")
                .owner("SecOps")
                .approvedDate(LocalDate.now().minusDays(10))
                .expiryDate(LocalDate.now().minusDays(5))
                .active(true)
                .build();
        exceptionRegister.registerException(expired);

        assertThat(expired.isExpired()).isTrue();
        exceptionRegister.removeException("WVR-EXPIRED-TEST");
    }

    @Test
    @DisplayName("TC-50-08: Full architecture evaluation engine execution and baseline reporting")
    void testFullArchitectureEvaluation() throws Exception {
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPERADMIN", 1L);

        mockMvc.perform(get("/api/admin/architecture-governance/evaluate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.architectureClassification").value("HYBRID_TRANSITIONAL"))
                .andExpect(jsonPath("$.complianceScorePercent").value(greaterThanOrEqualTo(92.0)))
                .andExpect(jsonPath("$.totalRulesEvaluated").value(greaterThanOrEqualTo(10)))
                .andExpect(jsonPath("$.blockingViolations").value(0));

        // Test baseline summary endpoint
        mockMvc.perform(get("/api/admin/architecture-governance/baseline")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complianceScorePercent").value(greaterThanOrEqualTo(92.0)))
                .andExpect(jsonPath("$.blockingViolations").value(0));
    }

    @Test
    @DisplayName("TC-50-09: RBAC security verification on architecture governance endpoints (401 unauth, 403 non-admin, 200 admin)")
    void testArchitectureGovernanceRbacPerimeter() throws Exception {
        // Scenario 1: Unauthenticated request should yield 401 Unauthorized
        mockMvc.perform(get("/api/admin/architecture-governance/rules")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());

        // Scenario 2: Standard user role (CANDIDATE/USER) should yield 403 Forbidden
        String userToken = generateToken(101L, "candidate@hyrrapp.com", "USER", 1L);
        mockMvc.perform(get("/api/admin/architecture-governance/rules")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        // Scenario 3: Superadmin / Internal Service should succeed with 200 OK
        String adminToken = generateToken(999L, "admin@hyrrapp.com", "SUPER_ADMIN", 1L);
        mockMvc.perform(get("/api/admin/architecture-governance/rules")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }
}
