package com.hyrrapp.modules.featureflag.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.featureflag.dto.AuditCategory;
import com.hyrrapp.modules.featureflag.dto.AuditOutcome;
import com.hyrrapp.modules.featureflag.dto.AuditResourceType;
import com.hyrrapp.modules.featureflag.entity.FeatureAuditLog;
import com.hyrrapp.modules.featureflag.repository.FeatureAuditLogRepository;
import com.hyrrapp.modules.featureflag.service.AuditIntegrityService;
import com.hyrrapp.modules.featureflag.service.FeatureAuditService;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class SuperAdminFeatureAuditControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FeatureAuditLogRepository auditLogRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private AuditIntegrityService integrityService;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Autowired
    private FeatureAuditService featureAuditService;

    private String superAdminToken;
    private String normalUserToken;
    private String companyAdminToken;
    private Company testCompany;
    private FeatureAuditLog seededLog;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        cleanupDatabase();

        // 1. Super Admin User
        User superAdmin = userRepository.findByEmail("superadmin_audit@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .firstName("Super")
                        .lastName("Admin")
                        .email("superadmin_audit@hyrrapp.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .role(Role.SUPER_ADMIN)
                        .active(true)
                        .build()));
        superAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdmin));

        // 2. Normal User
        User normalUser = userRepository.findByEmail("user_audit@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .firstName("Normal")
                        .lastName("User")
                        .email("user_audit@hyrrapp.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .role(Role.USER)
                        .active(true)
                        .build()));
        normalUserToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(normalUser));

        // 3. Company & Company Admin
        testCompany = companyRepository.findAll().stream().findFirst()
                .orElseGet(() -> companyRepository.save(Company.builder()
                        .name("Acme Corp")
                        .domain("acme.com")
                        .build()));

        User companyUser = userRepository.findByEmail("company_admin_audit@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .firstName("Company")
                        .lastName("Admin")
                        .email("company_admin_audit@hyrrapp.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .role(Role.COMPANY_ADMIN)
                        .active(true)
                        .build()));

        if (!companyMemberRepository.existsByUserIdAndCompanyId(companyUser.getId(), testCompany.getId())) {
            companyMemberRepository.save(CompanyMember.builder()
                    .company(testCompany)
                    .user(companyUser)
                    .role(CompanyRole.COMPANY_ADMIN)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build());
        }

        companyAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyUser, List.of(
                CompanyMember.builder().company(testCompany).user(companyUser).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build()
        )));

        // 4. Seed an audit log with valid SHA-256 hash using featureAuditService
        seededLog = featureAuditService.recordEvent(
                AuditCategory.CONFIGURATION,
                "FEATURE_FLAG_CREATED",
                AuditResourceType.FEATURE_FLAG,
                "10",
                "AI_RESUME_PARSER",
                "Production",
                testCompany.getId(),
                superAdmin.getId(),
                "superadmin_audit@hyrrapp.com",
                "SUPER_ADMIN",
                AuditOutcome.SUCCESS,
                "INITIAL_SEED",
                "Created feature flag AI_RESUME_PARSER",
                null,
                Map.of("enabled", true)
        );
    }

    @AfterEach
    void tearDown() {
        cleanupDatabase();
    }

    private void cleanupDatabase() {
        try {
            auditLogRepository.deleteAllInBatch();
        } catch (Exception e) {
            try {
                if (jdbcTemplate != null) {
                    jdbcTemplate.execute("DELETE FROM feature_audit_logs");
                }
            } catch (Exception ignored) {}
        }
    }

    @Test
    @DisplayName("Super Admin can successfully fetch paginated audit logs")
    void shouldAllowSuperAdminToAccessAuditLogs() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-audit")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.content[0].featureKey", is("AI_RESUME_PARSER")));
    }

    @Test
    @DisplayName("Unauthenticated request to feature-audit returns 401 Unauthorized")
    void shouldDenyUnauthenticatedAccessToSuperAdminAuditLogs() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-audit"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Non-Super-Admin user receives 403 Forbidden on super-admin audit endpoints")
    void shouldDenyNonSuperAdminAccessToSuperAdminAuditLogs() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-audit")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Company Admin receives 403 Forbidden on global super-admin audit endpoints")
    void shouldDenyCompanyUserAccessToSuperAdminAuditLogs() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-audit")
                        .header("Authorization", "Bearer " + companyAdminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Super Admin can fetch aggregated audit statistics")
    void shouldRetrieveAuditStatsForSuperAdmin() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-audit/stats")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.totalEvents", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.integrityStatus", is("VERIFIED")));
    }

    @Test
    @DisplayName("Super Admin can fetch single audit event details including hash verification")
    void shouldRetrieveAuditEventDetailById() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-audit/" + seededLog.getId())
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.action", is("FEATURE_FLAG_CREATED")))
                .andExpect(jsonPath("$.data.hashVerified", is(true)))
                .andExpect(jsonPath("$.data.recordHash", is(seededLog.getRecordHash())));
    }

    @Test
    @DisplayName("Super Admin can trigger cryptographic integrity check")
    void shouldExecuteIntegrityVerification() throws Exception {
        mockMvc.perform(post("/api/super-admin/feature-audit/verify-integrity")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("VERIFIED")))
                .andExpect(jsonPath("$.data.verificationAlgorithm", is("SHA-256")))
                .andExpect(jsonPath("$.data.verifiedRecords", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("Super Admin can export audit logs as CSV with proper headers")
    void shouldExportCsv() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-audit/export")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", containsString("attachment; filename=")));
    }

    @Test
    @DisplayName("Company user can retrieve their own company-scoped audit logs with tenant isolation")
    void shouldEnforceTenantIsolationOnCompanyAudit() throws Exception {
        mockMvc.perform(get("/api/company/feature-audit")
                        .header("Authorization", "Bearer " + companyAdminToken)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].companyId", is(testCompany.getId().intValue())));
    }

    @Test
    @DisplayName("User without company association is unauthorized on company audit endpoint")
    void shouldRejectUserWithoutCompanyOnCompanyAuditEndpoint() throws Exception {
        mockMvc.perform(get("/api/company/feature-audit")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Audit entity lifecycle guards enforce immutability")
    void shouldEnforceAuditRecordImmutability() {
        seededLog.setAction("TAMPERED_ACTION");
        assertThatThrownBy(() -> {
            auditLogRepository.saveAndFlush(seededLog);
        }).hasRootCauseInstanceOf(IllegalStateException.class);
    }
}
