package com.hyrrapp.modules.integration.controller;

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
import com.hyrrapp.modules.integration.repository.IntegrationAuditRunRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class IntegrationReadinessControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private IntegrationAuditRunRepository auditRunRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User superAdminUser;
    private User companyAdminUser;
    private User regularUser;

    private Company companyA;
    private Company companyB;

    private String superAdminToken;
    private String companyAdminToken;
    private String regularUserToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        companyMemberRepository.deleteAll();
        auditRunRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();

        // Seed companies
        companyA = companyRepository.save(Company.builder()
                .name("Acme Corporation")
                .domain("acme.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Logistics")
                .domain("beta.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build());

        // 1. Super Admin
        superAdminUser = userRepository.save(User.builder()
                .email("integ-superadmin@hyrrapp.com")
                .firstName("Platform")
                .lastName("SuperAdmin")
                .name("Platform SuperAdmin")
                .password(passwordEncoder.encode("Secret123!"))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());
        superAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdminUser));

        // 2. Company Admin (Company A)
        companyAdminUser = userRepository.save(User.builder()
                .email("integ-compadmin@acme.com")
                .firstName("Acme")
                .lastName("Admin")
                .name("Acme Admin")
                .password(passwordEncoder.encode("Secret123!"))
                .role(Role.USER)
                .active(true)
                .build());

        CompanyMember memberA = companyMemberRepository.save(CompanyMember.builder()
                .user(companyAdminUser)
                .company(companyA)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyAdminUser, List.of(memberA)));

        // 3. Regular candidate user (No company membership)
        regularUser = userRepository.save(User.builder()
                .email("integ-candidate@gmail.com")
                .firstName("Jane")
                .lastName("Candidate")
                .name("Jane Candidate")
                .password(passwordEncoder.encode("Secret123!"))
                .role(Role.USER)
                .active(true)
                .build());
        regularUserToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regularUser));
    }

    @Test
    @DisplayName("Unauthenticated request to readiness overview must be rejected with 401")
    void testUnauthenticatedAccessRejected() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/readiness/overview"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Super Admin can retrieve complete platform integration readiness overview")
    void testSuperAdminAccessOverview() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/readiness/overview")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.overallReadinessScore", greaterThan(0)))
                .andExpect(jsonPath("$.data.module01Status", is("VERIFIED")))
                .andExpect(jsonPath("$.data.components", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.data.roadmapModules", hasSize(32)))
                .andExpect(jsonPath("$.data.canTriggerAudit", is(true)));
    }

    @Test
    @DisplayName("Company Admin receives tenant-scoped readiness overview without sensitive system diagnostics")
    void testCompanyAdminAccessOverview() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/readiness/overview")
                        .header("Authorization", "Bearer " + companyAdminToken)
                        .header("X-Company-ID", companyA.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.companyName", is("Acme Corporation")))
                .andExpect(jsonPath("$.data.canTriggerAudit", is(true)));
    }

    @Test
    @DisplayName("Tenant Isolation: Company Admin of Company A cannot supply Company B ID")
    void testCrossCompanyTenantAccessForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/readiness/overview")
                        .param("companyId", companyB.getId().toString())
                        .header("Authorization", "Bearer " + companyAdminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Candidate user receives personal-scope readiness and cannot trigger audit")
    void testCandidateUserScope() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/readiness/overview")
                        .header("Authorization", "Bearer " + regularUserToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.canTriggerAudit", is(false)));
    }

    @Test
    @DisplayName("Super Admin can execute fresh architecture audit and persist telemetry")
    void testExecuteAuditBySuperAdmin() throws Exception {
        mockMvc.perform(post("/api/v1/integrations/readiness/audit")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.runId", notNullValue()))
                .andExpect(jsonPath("$.data.executedBy", is("integ-superadmin@hyrrapp.com")))
                .andExpect(jsonPath("$.data.status", is("COMPLETED")));

        assertThat(auditRunRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Regular candidate is forbidden from triggering architecture audit")
    void testExecuteAuditForbiddenForCandidate() throws Exception {
        mockMvc.perform(post("/api/v1/integrations/readiness/audit")
                        .header("Authorization", "Bearer " + regularUserToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Roadmap endpoint returns all 32 modules and Phase contracts")
    void testGetRoadmap() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/readiness/roadmap")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(32)))
                .andExpect(jsonPath("$.data[0].moduleNumber", is(1)))
                .andExpect(jsonPath("$.data[0].status", is("VERIFIED")))
                .andExpect(jsonPath("$.data[31].moduleNumber", is(32)));
    }

    @Test
    @DisplayName("Role-to-Capability matrix endpoint returns verified access rules")
    void testGetCapabilityMatrix() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/readiness/matrix")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(greaterThan(10))));
    }

    @Test
    @DisplayName("Integration Readiness HTML UI is served correctly by WebMvc static resource handler")
    void testGetReadinessUiHtml() throws Exception {
        mockMvc.perform(get("/app/integrations/readiness/index.html"))
                .andExpect(status().isOk());
    }
}
