package com.hyrrapp.search.governance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end integration tests for Module 41 — Platform Administration, Audit, and Search Governance
 * via privileged administrative endpoints (/api/v1/search/admin/governance/**).
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 41 — Search Platform Admin & Governance API Integration Tests")
class SearchPlatformAdminApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SearchGovernanceService governanceService;

    @Autowired
    private SearchGovernanceAuditService auditService;

    private SearchPrincipal adminPrincipal;
    private SearchPrincipal superAdminPrincipal;
    private SearchPrincipal recruiterPrincipal;
    private SearchPrincipal companyAdminPrincipal;
    private SearchPrincipal companyOwnerPrincipal;
    private SearchPrincipal interviewerPrincipal;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        adminPrincipal = SearchPrincipal.of(101L, "admin@hyrrapp.com", "ADMIN", null);
        superAdminPrincipal = SearchPrincipal.of(102L, "superadmin@hyrrapp.com", "SUPERADMIN", null);
        recruiterPrincipal = SearchPrincipal.of(201L, "recruiter@hyrrapp.com", "RECRUITER", 10L);
        companyAdminPrincipal = SearchPrincipal.of(202L, "company-admin@hyrrapp.com", "COMPANY_ADMIN", 10L);
        companyOwnerPrincipal = SearchPrincipal.of(203L, "company-owner@hyrrapp.com", "COMPANY_OWNER", 10L);
        interviewerPrincipal = SearchPrincipal.of(204L, "interviewer@hyrrapp.com", "INTERVIEWER", 10L);

        // Reset governance policies to defaults before each test
        governanceService.resetPoliciesToDefaults("test-setup@hyrrapp.com", "init-trace");
        auditService.clear();
    }

    @Test
    @DisplayName("GET /overview should be 403 Forbidden for unauthenticated callers")
    void shouldDenyUnauthenticatedAccessToOverview() throws Exception {
        mockMvc.perform(get("/api/v1/search/admin/governance/overview"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /overview should be 403 Forbidden for company-level roles (Recruiter, Company Admin, Owner, Interviewer)")
    void shouldDenyCompanyRolesAccessToOverview() throws Exception {
        // Recruiter
        mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                        .with(SecurityMockMvcRequestPostProcessors.user(recruiterPrincipal)))
                .andExpect(status().isForbidden());

        // Company Admin
        mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                        .with(SecurityMockMvcRequestPostProcessors.user(companyAdminPrincipal)))
                .andExpect(status().isForbidden());

        // Company Owner
        mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                        .with(SecurityMockMvcRequestPostProcessors.user(companyOwnerPrincipal)))
                .andExpect(status().isForbidden());

        // Interviewer
        mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                        .with(SecurityMockMvcRequestPostProcessors.user(interviewerPrincipal)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /overview should return 200 OK with full platform overview for ROLE_ADMIN")
    void shouldReturnOverviewForAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.platformName", containsString("HUSP")))
                .andExpect(jsonPath("$.data.clusterStatus", notNullValue()))
                .andExpect(jsonPath("$.data.clusterEngine", notNullValue()))
                .andExpect(jsonPath("$.data.totalManagedIndices", equalTo(4)))
                .andExpect(jsonPath("$.data.supportedDomains", hasItems("JOB", "CANDIDATE", "COMPANY", "DOCUMENT")))
                .andExpect(jsonPath("$.data.queryLimits.defaultPageSize", equalTo(20)))
                .andExpect(jsonPath("$.data.queryLimits.maxPageSize", equalTo(50)));
    }

    @Test
    @DisplayName("GET /overview should return 200 OK for ROLE_SUPERADMIN")
    void shouldReturnOverviewForSuperAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                        .with(SecurityMockMvcRequestPostProcessors.user(superAdminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.totalManagedIndices", equalTo(4)));
    }

    @Test
    @DisplayName("GET /policies should return 200 OK with effective and default governance policies")
    void shouldReturnGovernancePoliciesForAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/search/admin/governance/policies")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.effectiveDefaultPageSize", equalTo(20)))
                .andExpect(jsonPath("$.data.effectiveMaxPageSize", equalTo(50)))
                .andExpect(jsonPath("$.data.strictDynamicMapping", equalTo(true)))
                .andExpect(jsonPath("$.data.tenantIsolationEnforced", equalTo(true)))
                .andExpect(jsonPath("$.data.destructiveOperationsPermitted", equalTo(false)));
    }

    @Test
    @DisplayName("GET /indices should return all 4 canonical index families and metadata")
    void shouldReturnIndexSummariesForAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/search/admin/governance/indices")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data", hasSize(4)))
                .andExpect(jsonPath("$.data[*].family", hasItems("JOB", "CANDIDATE", "COMPANY", "DOCUMENT")));
    }

    @Test
    @DisplayName("PUT /policies should update governance query limits and record audit record")
    void shouldUpdateGovernancePoliciesForAdmin() throws Exception {
        SearchGovernanceUpdateCommand command = SearchGovernanceUpdateCommand.builder()
                .defaultPageSize(25)
                .maxPageSize(45)
                .destructiveOperationsPermitted(false)
                .reason("Optimizing search pagination limits")
                .build();

        mockMvc.perform(put("/api/v1/search/admin/governance/policies")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.effectiveDefaultPageSize", equalTo(25)))
                .andExpect(jsonPath("$.data.effectiveMaxPageSize", equalTo(45)));

        // Verify audit log has the update entry
        mockMvc.perform(get("/api/v1/search/admin/governance/audit-log")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", not(empty())))
                .andExpect(jsonPath("$.data[0].actor", equalTo("admin@hyrrapp.com")));
    }

    @Test
    @DisplayName("PUT /policies should reject defaultPageSize exceeding maxPageSize")
    void shouldRejectInvalidPageSizeInvariants() throws Exception {
        SearchGovernanceUpdateCommand command = SearchGovernanceUpdateCommand.builder()
                .defaultPageSize(40)
                .maxPageSize(20)
                .reason("Invalid bounds")
                .build();

        mockMvc.perform(put("/api/v1/search/admin/governance/policies")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("POST /indices/provision should safely execute index provisioning for all families")
    void shouldTriggerIndexProvisioningAll() throws Exception {
        mockMvc.perform(post("/api/v1/search/admin/governance/indices/provision")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal))
                        .param("family", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.target", equalTo("ALL")))
                .andExpect(jsonPath("$.data.status", equalTo("SUCCESS")));
    }

    @Test
    @DisplayName("POST /indices/provision should safely execute index provisioning for single family")
    void shouldTriggerIndexProvisioningSingleFamily() throws Exception {
        mockMvc.perform(post("/api/v1/search/admin/governance/indices/provision")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal))
                        .param("family", "JOB"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.target", equalTo("JOB")));
    }

    @Test
    @DisplayName("POST /policies/reset should reset policies to defaults and log audit record")
    void shouldResetGovernancePoliciesToDefaults() throws Exception {
        // First mutate
        SearchGovernanceUpdateCommand command = SearchGovernanceUpdateCommand.builder()
                .defaultPageSize(30)
                .maxPageSize(40)
                .build();

        governanceService.updatePolicies(command, "admin@hyrrapp.com", "test-trace");

        // Then reset
        mockMvc.perform(post("/api/v1/search/admin/governance/policies/reset")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.effectiveDefaultPageSize", equalTo(20)))
                .andExpect(jsonPath("$.data.effectiveMaxPageSize", equalTo(50)));
    }

    @Test
    @DisplayName("GET /audit-log should be 403 Forbidden for company administrators")
    void shouldDenyAuditLogQueryForCompanyAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/search/admin/governance/audit-log")
                        .with(SecurityMockMvcRequestPostProcessors.user(companyAdminPrincipal)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Overview should not expose secrets or passwords in host strings")
    void shouldMaskCredentialsInOverview() throws Exception {
        mockMvc.perform(get("/api/v1/search/admin/governance/overview")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.clusterHosts[0]", not(containsString("password"))));
    }
}
