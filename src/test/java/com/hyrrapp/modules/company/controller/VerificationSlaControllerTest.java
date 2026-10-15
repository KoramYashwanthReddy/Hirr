package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.ManualEscalationRequest;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationCaseSlaTrackerRepository;
import com.hyrrapp.modules.company.repository.VerificationEscalationHistoryRepository;
import com.hyrrapp.modules.company.service.VerificationSlaService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 20: Verification SLA Controller REST & Security Tests")
public class VerificationSlaControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private VerificationSlaService slaService;

    @Autowired
    private VerificationCaseSlaTrackerRepository trackerRepository;

    @Autowired
    private VerificationEscalationHistoryRepository historyRepository;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String adminToken;
    private String userToken;
    private String ownerToken;
    private CompanyVerificationCase testCase;

    @BeforeEach
    public void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        User adminUser = userRepository.save(User.builder()
                .firstName("Super")
                .lastName("Admin")
                .name("Super Admin")
                .email("admin-sla-" + UUID.randomUUID() + "@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        User regularUser = userRepository.save(User.builder()
                .firstName("Regular")
                .lastName("User")
                .name("Regular User")
                .email("user-sla-" + UUID.randomUUID() + "@gmail.com")
                .password("encoded_pass")
                .role(Role.USER)
                .active(true)
                .build());

        User ownerUser = userRepository.save(User.builder()
                .firstName("Owner")
                .lastName("User")
                .name("Owner User")
                .email("owner-sla-" + UUID.randomUUID() + "@company.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        adminToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(adminUser));
        userToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regularUser));
        ownerToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(ownerUser));

        Company company = companyRepository.save(Company.builder()
                .name("SLA Test Enterprise " + UUID.randomUUID().toString().substring(0, 5))
                .domain("slatest.com")
                .country("India")
                .status("UNDER_VERIFICATION")
                .verification("PENDING")
                .verificationStatus("UNDER_REVIEW")
                .build());

        testCase = new CompanyVerificationCase();
        testCase.setCaseNumber("HIRR-VER-SLA-" + UUID.randomUUID().toString().substring(0, 4));
        testCase.setCompany(company);
        testCase.setOwnerUser(ownerUser);
        testCase.setStatus(VerificationCaseStatus.UNDER_REVIEW);
        testCase.setAssignedReviewer(adminUser);
        testCase = caseRepository.save(testCase);

        slaService.initializeOrUpdateCaseSla(testCase);
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when unauthenticated request calls SLA endpoints")
    void testUnauthenticatedAccessReturns401() throws Exception {
        mockMvc.perform(get("/api/admin/verifications/sla/dashboard"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should return 403 Forbidden when regular USER or COMPANY_OWNER calls SLA admin endpoints")
    void testUnauthorizedRoleReturns403() throws Exception {
        mockMvc.perform(get("/api/admin/verifications/sla/dashboard")
                        .header("Authorization", userToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/verifications/sla/dashboard")
                        .header("Authorization", ownerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should return 200 OK with SLA dashboard summary for SUPER_ADMIN")
    void testGetSlaDashboardSuccess() throws Exception {
        mockMvc.perform(get("/api/admin/verifications/sla/dashboard")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalActiveCases").isNumber())
                .andExpect(jsonPath("$.data.onTrackCount").isNumber());
    }

    @Test
    @DisplayName("Should return 200 OK with SLA policies list for ADMIN")
    void testGetSlaPoliciesSuccess() throws Exception {
        mockMvc.perform(get("/api/admin/verifications/sla/policies")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("Should return 200 OK with case SLA detail")
    void testGetCaseSlaDetailSuccess() throws Exception {
        mockMvc.perform(get("/api/admin/verifications/sla/cases/" + testCase.getId())
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.caseNumber").value(testCase.getCaseNumber()))
                .andExpect(jsonPath("$.data.slaStatus").isNotEmpty());
    }

    @Test
    @DisplayName("Should return 400 Bad Request when manual escalation reason is blank")
    void testManualEscalateValidationFailure() throws Exception {
        ManualEscalationRequest request = ManualEscalationRequest.builder()
                .reason("")
                .build();

        mockMvc.perform(post("/api/admin/verifications/sla/cases/" + testCase.getId() + "/escalate")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should return 200 OK when valid manual escalation is submitted by ADMIN")
    void testManualEscalateSuccess() throws Exception {
        ManualEscalationRequest request = ManualEscalationRequest.builder()
                .reason("Urgent review requested by Super Admin")
                .build();

        mockMvc.perform(post("/api/admin/verifications/sla/cases/" + testCase.getId() + "/escalate")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.slaStatus").value("ESCALATED"));
    }

    @Test
    @DisplayName("Should return 200 OK when triggering SLA evaluation on-demand")
    void testEvaluateNowSuccess() throws Exception {
        mockMvc.perform(post("/api/admin/verifications/sla/evaluate-now")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
