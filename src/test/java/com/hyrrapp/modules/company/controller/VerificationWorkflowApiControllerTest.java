package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.SaveStageDataRequest;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.VerificationWorkflowConfigService;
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

import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class VerificationWorkflowApiControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private VerificationWorkflowConfigService workflowConfigService;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String ownerAuthToken;
    private String adminAuthToken;
    private User ownerUser;
    private User adminUser;
    private Company testCompany;

    @BeforeEach
    public void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        workflowConfigService.ensureDefaultWorkflowInitialized();

        ownerUser = userRepository.save(User.builder()
                .firstName("Owner")
                .lastName("Workflow")
                .name("Owner Workflow")
                .email("owner-wf-" + UUID.randomUUID() + "@corp.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        adminUser = userRepository.save(User.builder()
                .firstName("Super")
                .lastName("Admin")
                .name("Super Admin")
                .email("superadmin-" + UUID.randomUUID() + "@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        testCompany = companyRepository.save(Company.builder()
                .name("Workflow Test Corp " + UUID.randomUUID().toString().substring(0, 5))
                .domain("workflowtest.com")
                .country("India")
                .status("UNDER_VERIFICATION")
                .verification("PENDING")
                .verificationStatus("UNDER_REVIEW")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(testCompany)
                .user(ownerUser)
                .role(com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .build());

        ownerAuthToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(ownerUser));
        adminAuthToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(adminUser));
    }

    @Test
    @DisplayName("GET /api/company-verification/workflow returns 200 with initialized active stages")
    public void testGetActiveWorkflowReturns200() throws Exception {
        mockMvc.perform(get("/api/company-verification/workflow")
                        .header("Authorization", ownerAuthToken)
                        .param("companyId", testCompany.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.companyId", is(testCompany.getId().intValue())))
                .andExpect(jsonPath("$.data.stages", not(empty())))
                .andExpect(jsonPath("$.data.stages[0].stageKey", is("COMPANY_IDENTITY")))
                .andExpect(jsonPath("$.data.stages[2].stageKey", is("TAX_IDENTIFICATION")))
                .andExpect(jsonPath("$.data.stages[2].isApplicable", is(false)))
                .andExpect(jsonPath("$.data.stages[2].status", is("NOT_APPLICABLE")));
    }

    @Test
    @DisplayName("POST /api/company-verification/workflow/stages/{stageKey}/start transitions stage to IN_PROGRESS")
    public void testStartStageTransitionsStatus() throws Exception {
        mockMvc.perform(post("/api/company-verification/workflow/stages/COMPANY_IDENTITY/start")
                        .header("Authorization", ownerAuthToken)
                        .param("companyId", testCompany.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.stageKey", is("COMPANY_IDENTITY")))
                .andExpect(jsonPath("$.data.status", is("IN_PROGRESS")));
    }

    @Test
    @DisplayName("PUT /api/company-verification/workflow/stages/{stageKey}/save saves draft payload")
    public void testSaveStageDataSavesDraft() throws Exception {
        SaveStageDataRequest req = SaveStageDataRequest.builder()
                .stageKey("COMPANY_IDENTITY")
                .dataMap(Map.of(
                        "legalName", "Workflow Test Corp Ltd",
                        "registrationNumber", "U72200TG2026PTC123456"
                ))
                .build();

        mockMvc.perform(post("/api/company-verification/workflow/stages/COMPANY_IDENTITY/start")
                        .header("Authorization", ownerAuthToken)
                        .param("companyId", testCompany.getId().toString()))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/company-verification/workflow/stages/COMPANY_IDENTITY/save")
                        .header("Authorization", ownerAuthToken)
                        .param("companyId", testCompany.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.stageData", containsString("Workflow Test Corp Ltd")));
    }

    @Test
    @DisplayName("GET /api/admin/verification-workflows/active returns 200 for authorized admin")
    public void testGetAdminActiveWorkflow() throws Exception {
        mockMvc.perform(get("/api/admin/verification-workflows/active")
                        .header("Authorization", adminAuthToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.workflowKey", is("STANDARD_COMPANY_VERIFICATION")))
                .andExpect(jsonPath("$.data.stages", hasSize(greaterThanOrEqualTo(6))));
    }

    @Test
    @DisplayName("POST /api/admin/verification-workflows/preview returns dynamic stage evaluation")
    public void testWorkflowPreviewEndpoint() throws Exception {
        mockMvc.perform(post("/api/admin/verification-workflows/preview")
                        .header("Authorization", adminAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyType", "PRIVATE_LIMITED",
                                "jurisdiction", "INDIA",
                                "registrationType", "GST_REGISTERED"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.stages", not(empty())))
                .andExpect(jsonPath("$.data.stages[2].isApplicable", is(true)));

        mockMvc.perform(post("/api/admin/verification-workflows/preview")
                        .header("Authorization", adminAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "companyType", "PRIVATE_LIMITED",
                                "jurisdiction", "INDIA",
                                "registrationType", "NON_GST"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stages[2].isApplicable", is(false)))
                .andExpect(jsonPath("$.data.stages[2].isMandatory", is(false)));
    }
}
