package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class CompanyVerificationArchitectureControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String authToken;
    private User testUser;
    private Company testCompany;

    @BeforeEach
    public void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        testUser = userRepository.save(User.builder()
                .firstName("Arch")
                .lastName("Tester")
                .name("Arch Tester")
                .email("arch-tester-" + UUID.randomUUID() + "@corp.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        testCompany = companyRepository.save(Company.builder()
                .name("Arch Test Company " + UUID.randomUUID().toString().substring(0, 5))
                .domain("archtest.com")
                .status("UNDER_VERIFICATION")
                .verification("PENDING")
                .verificationStatus("UNDER_REVIEW")
                .build());

        UserPrincipal principal = UserPrincipal.create(testUser);
        authToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(principal);
    }

    @Test
    @DisplayName("GET /api/company-verification/architecture-overview returns 200 with Module 1 foundation details")
    public void testGetArchitectureOverview_Authenticated_Returns200() throws Exception {
        mockMvc.perform(get("/api/company-verification/architecture-overview")
                        .header("Authorization", authToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.moduleNumber").value("Module 1"))
                .andExpect(jsonPath("$.data.architectureStatus").value("FOUNDATION_ESTABLISHED"))
                .andExpect(jsonPath("$.data.domainAggregates", hasSize(greaterThanOrEqualTo(8))))
                .andExpect(jsonPath("$.data.securityBoundaries", hasSize(greaterThanOrEqualTo(5))))
                .andExpect(jsonPath("$.data.reusedComponents", hasSize(greaterThanOrEqualTo(5))))
                .andExpect(jsonPath("$.data.plannedStages", hasSize(6)));
    }

    @Test
    @DisplayName("GET /api/company-verification/stages/catalog returns all 6 canonical progressive stages")
    public void testGetStagesCatalog_Returns200WithSixStages() throws Exception {
        mockMvc.perform(get("/api/company-verification/stages/catalog")
                        .header("Authorization", authToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(6)))
                .andExpect(jsonPath("$.data[0].sequence").value(1))
                .andExpect(jsonPath("$.data[0].stageType").value("REGISTRATION"))
                .andExpect(jsonPath("$.data[5].sequence").value(6))
                .andExpect(jsonPath("$.data[5].stageType").value("FINAL_REVIEW"));
    }

    @Test
    @DisplayName("POST /api/company-verification/access-policy/evaluate simulates policy rules across states")
    public void testEvaluateAccessPolicySimulation() throws Exception {
        Map<String, String> request = Map.of(
                "status", "UNDER_REVIEW",
                "role", "COMPANY_OWNER"
        );

        mockMvc.perform(post("/api/company-verification/access-policy/evaluate")
                        .header("Authorization", authToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.verificationStatus").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.data.recruitmentAccessGranted").value(false))
                .andExpect(jsonPath("$.data.portalAccessGranted").value(true))
                .andExpect(jsonPath("$.data.features.POST_JOBS").value(false));
    }

    @Test
    @DisplayName("GET /api/company-verification/access-policy returns caller company policy")
    public void testGetCallerAccessPolicy() throws Exception {
        mockMvc.perform(get("/api/company-verification/access-policy")
                        .header("Authorization", authToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.policyVersion").value("v1.0-module1"));
    }

    @Test
    @DisplayName("Security: Unauthenticated request to /api/company-verification/architecture-overview is rejected with 401")
    public void testUnauthenticatedAccessRejected() throws Exception {
        mockMvc.perform(get("/api/company-verification/architecture-overview"))
                .andExpect(status().isUnauthorized());
    }
}
