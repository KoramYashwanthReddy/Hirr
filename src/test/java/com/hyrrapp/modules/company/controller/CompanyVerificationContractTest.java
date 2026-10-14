package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.service.VerificationStateMachineService;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 4: Verification API Contracts & Security Boundaries Test")
public class CompanyVerificationContractTest {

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
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private VerificationWorkflowConfigService workflowConfigService;

    @Autowired
    private VerificationStateMachineService stateMachineService;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String ownerAuthToken;
    private String adminAuthToken;
    private String otherOwnerAuthToken;

    private User ownerUser;
    private User adminUser;
    private User otherOwnerUser;

    private Company testCompany;
    private Company otherCompany;

    private CompanyVerificationCase verificationCase;

    @BeforeEach
    public void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        workflowConfigService.ensureDefaultWorkflowInitialized();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // Owner User & Company A
        ownerUser = userRepository.save(User.builder()
                .firstName("Alice")
                .lastName("Owner")
                .name("Alice Owner")
                .email("alice." + suffix + "@acmetest.com")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        testCompany = companyRepository.save(Company.builder()
                .name("Acme Test Corp " + suffix)
                .legalRegisteredName("Acme Test Technologies Private Limited")
                .businessRegistrationNo("U72200KA2021PTC" + suffix.toUpperCase())
                .country("India")
                .taxIdEin("29AAAAA0000A1Z5")
                .domain("acmetest-" + suffix + ".com")
                .email(ownerUser.getEmail())
                .phone("+91 9876543210")
                .address("Bangalore, Karnataka")
                .verificationStatus("UNDER_REVIEW")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(testCompany)
                .user(ownerUser)
                .role(com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .build());

        // Platform Admin
        adminUser = userRepository.save(User.builder()
                .firstName("Super")
                .lastName("Admin")
                .name("Super Admin")
                .email("admin." + suffix + "@platform.internal")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .role(Role.ADMIN)
                .active(true)
                .build());

        // Other Owner User & Company B (For cross-tenant testing)
        otherOwnerUser = userRepository.save(User.builder()
                .firstName("Bob")
                .lastName("Tenant")
                .name("Bob Tenant")
                .email("bob." + suffix + "@othertenant.com")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        otherCompany = companyRepository.save(Company.builder()
                .name("Other Tenant Corp " + suffix)
                .legalRegisteredName("Other Tenant Private Limited")
                .businessRegistrationNo("U72200MH2021PTC" + suffix.toUpperCase())
                .country("India")
                .domain("othertenant-" + suffix + ".com")
                .email(otherOwnerUser.getEmail())
                .verificationStatus("UNDER_REVIEW")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(otherCompany)
                .user(otherOwnerUser)
                .role(com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .build());

        ownerAuthToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(ownerUser));
        adminAuthToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(adminUser));
        otherOwnerAuthToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(otherOwnerUser));

        // Initialize active workflow for testCompany
        ActiveWorkflowCaseDto activeWf = stateMachineService.getActiveWorkflowForCompany(testCompany.getId(), ownerUser.getEmail());
        verificationCase = caseRepository.findById(activeWf.getCaseId()).orElseThrow();
    }

    // =========================================================================
    // 1. VERIFICATION OVERVIEW & STAGES CONTRACT
    // =========================================================================

    @Test
    @DisplayName("GET /api/v1/company-verification/overview: returns sanitized overview and stages")
    public void testGetVerificationOverview() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/overview")
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.companyId", is(testCompany.getId().intValue())))
                .andExpect(jsonPath("$.data.companyName", containsString("Acme Test Corp")))
                .andExpect(jsonPath("$.data.stages", not(empty())))
                .andExpect(jsonPath("$.data.notes").doesNotExist()); // internal notes must be null/omitted for company user
    }

    @Test
    @DisplayName("Backward Compatibility: GET /api/company-verification/overview also succeeds")
    public void testDualPathBackwardCompatibility() throws Exception {
        mockMvc.perform(get("/api/company-verification/overview")
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.companyId", is(testCompany.getId().intValue())));
    }

    @Test
    @DisplayName("GET /api/v1/company-verification/stages: returns complete stage list")
    public void testGetVerificationStages() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/stages")
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(6))));
    }

    @Test
    @DisplayName("GET /api/v1/company-verification/stages/{stageKey}/requirements: returns requirements schema")
    public void testGetStageRequirements() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/stages/COMPANY_IDENTITY/requirements")
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.stageKey", is("COMPANY_IDENTITY")))
                .andExpect(jsonPath("$.data.isMandatory", is(true)));
    }

    // =========================================================================
    // 2. COMPANY INFORMATION CONTRACT & VALIDATION
    // =========================================================================

    @Test
    @DisplayName("GET /api/v1/company-verification/company-info: returns legal profile")
    public void testGetCompanyInformation() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/company-info")
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.legalName", is("Acme Test Technologies Private Limited")))
                .andExpect(jsonPath("$.data.country", is("India")));
    }

    @Test
    @DisplayName("PUT /api/v1/company-verification/company-info: updates legal info with valid payload")
    public void testUpdateCompanyInformationValid() throws Exception {
        CompanyInformationUpdateRequest updateReq = CompanyInformationUpdateRequest.builder()
                .legalName("Acme Global Solutions Private Limited")
                .displayName("Acme Global Solutions")
                .businessRegistrationNumber("U72200KA2021PTC888888")
                .companyType("PRIVATE_LIMITED")
                .industry("Information Technology")
                .companySize("11-50")
                .foundedYear(2012)
                .country("India")
                .taxId("29AAAAA0000A1Z5")
                .contactEmail("compliance@acmeglobal.com")
                .websiteUrl("https://acmeglobal.com")
                .businessAddress("123 Tech Park, Bangalore")
                .build();

        mockMvc.perform(put("/api/v1/company-verification/company-info")
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.legalName", is("Acme Global Solutions Private Limited")))
                .andExpect(jsonPath("$.data.displayName", is("Acme Global Solutions")))
                .andExpect(jsonPath("$.data.industry", is("Information Technology")))
                .andExpect(jsonPath("$.data.companySize", is("11-50")))
                .andExpect(jsonPath("$.data.foundedYear", is(2012)))
                .andExpect(jsonPath("$.data.profileCompletionPercentage", is(100)));

        ActiveWorkflowCaseDto refreshedWorkflow = stateMachineService.getActiveWorkflowForCompany(testCompany.getId(), ownerUser.getEmail());
        StageExecutionDto taxStage = refreshedWorkflow.getStages().stream()
                .filter(stage -> "TAX_IDENTIFICATION".equals(stage.getStageKey()))
                .findFirst().orElseThrow();
        assertTrue(taxStage.isApplicable(), "A valid explicitly supplied GSTIN should activate its configured conditional stage");
        assertEquals("LOCKED", taxStage.getStatus(), "The stage remains locked until its prerequisite is reviewed");
    }

    @Test
    @DisplayName("PUT /api/v1/company-verification/company-info rejects server-controlled properties")
    public void testCompanyInformationRejectsVerificationStatusProperty() throws Exception {
        String payload = "{\"legalName\":\"Acme Test Technologies Private Limited\","
                + "\"businessRegistrationNumber\":\"U72200KA2021PTC888888\","
                + "\"companyType\":\"PRIVATE_LIMITED\",\"country\":\"India\","
                + "\"contactEmail\":\"owner@acmetest.com\",\"verificationStatus\":\"APPROVED\"}";
        mockMvc.perform(put("/api/v1/company-verification/company-info")
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PUT /api/v1/company-verification/company-info: returns 400 with fieldErrors when legalName is blank")
    public void testUpdateCompanyInformationValidationError() throws Exception {
        CompanyInformationUpdateRequest invalidReq = CompanyInformationUpdateRequest.builder()
                .legalName("") // Blank!
                .businessRegistrationNumber("U72200KA2021PTC888888")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .contactEmail("invalid-email")
                .build();

        mockMvc.perform(put("/api/v1/company-verification/company-info")
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.legalName", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.contactEmail", notNullValue()));
    }

    // =========================================================================
    // 3. STAGE SUBMISSION CONTRACT & VALIDATION
    // =========================================================================

    @Test
    @DisplayName("POST /api/v1/company-verification/stages/{stageKey}/submit: succeeds when declaration is accepted")
    public void testSubmitStageValid() throws Exception {
        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("COMPANY_IDENTITY")
                .declarationAccepted(true)
                .submissionNotes("All details verified and submitted")
                .stageData(Map.of("legalName", "Acme Test Corp", "tradeName", "Acme", "website", "https://acme.com", "industryCategory", "IT", "businessType", "CORP"))
                .build();

        mockMvc.perform(post("/api/v1/company-verification/stages/COMPANY_IDENTITY/submit")
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.stageKey", is("COMPANY_IDENTITY")));
    }

    @Test
    @DisplayName("POST /api/v1/company-verification/stages/{stageKey}/submit: returns 400 when declarationAccepted is false")
    public void testSubmitStageDeclarationRejected() throws Exception {
        StageSubmissionRequest req = StageSubmissionRequest.builder()
                .stageKey("COMPANY_IDENTITY")
                .declarationAccepted(false) // Not accepted
                .submissionNotes("Notes without declaration")
                .build();

        mockMvc.perform(post("/api/v1/company-verification/stages/COMPANY_IDENTITY/submit")
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.declarationAccepted", notNullValue()));
    }

    // =========================================================================
    // 4. SECURITY & AUTHORIZATION BOUNDARIES
    // =========================================================================

    @Test
    @DisplayName("Cross-Tenant Isolation: Tenant A cannot access Tenant B's case using companyId parameter")
    public void testCrossTenantAccessForbidden() throws Exception {
        // Owner of Company A requests Company B's overview
        mockMvc.perform(get("/api/v1/company-verification/overview")
                        .param("companyId", otherCompany.getId().toString())
                        .header("Authorization", "Bearer " + ownerAuthToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Reviewer Security: Company Owner cannot access reviewer decision endpoint")
    public void testCompanyOwnerCannotRecordReviewerDecision() throws Exception {
        StageDecisionRequest req = StageDecisionRequest.builder()
                .decision("APPROVE_STAGE")
                .reviewerReason("Owner attempting to self-approve")
                .build();

        mockMvc.perform(post("/api/v1/company-verification/review/cases/" + verificationCase.getId() + "/stages/COMPANY_IDENTITY/decision")
                        .header("Authorization", "Bearer " + ownerAuthToken) // Non-admin caller!
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Reviewer API: Admin can record valid reviewer decision")
    public void testAdminRecordReviewerDecision() throws Exception {
        StageDecisionRequest req = StageDecisionRequest.builder()
                .decision("APPROVE_STAGE")
                .reviewerReason("All details verified against corporate affairs registry")
                .internalNotes("Verified on MCA portal")
                .build();

        mockMvc.perform(post("/api/v1/company-verification/review/cases/" + verificationCase.getId() + "/stages/COMPANY_IDENTITY/decision")
                        .header("Authorization", "Bearer " + adminAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", anyOf(is("COMPLETED"), is("APPROVED"))));
    }

    @Test
    @DisplayName("Reviewer API: Admin cannot reject without providing reviewer reason")
    public void testAdminRejectionWithoutReasonRejected() throws Exception {
        StageDecisionRequest req = StageDecisionRequest.builder()
                .decision("REJECT_STAGE")
                .reviewerReason(null) // missing reason
                .build();

        mockMvc.perform(post("/api/v1/company-verification/review/cases/" + verificationCase.getId() + "/stages/COMPANY_IDENTITY/decision")
                        .header("Authorization", "Bearer " + adminAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Unauthenticated requests receive 401 Unauthorized")
    public void testUnauthenticatedRequestsDenied() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/overview")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }
}
