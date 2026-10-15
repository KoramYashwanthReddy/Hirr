package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.ActiveWorkflowCaseDto;
import com.hyrrapp.modules.company.dto.AssignReviewerRequest;
import com.hyrrapp.modules.company.dto.StageReviewRequest;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationDocumentRepository;
import com.hyrrapp.modules.company.repository.VerificationStageRepository;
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
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
public class CompanyVerificationRbacIntegrationTest {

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
    private VerificationStageRepository stageRepository;

    @Autowired
    private VerificationDocumentRepository documentRepository;

    @Autowired
    private VerificationWorkflowConfigService workflowConfigService;

    @Autowired
    private VerificationStateMachineService stateMachineService;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User ownerA;
    private User ownerB;
    private User reviewerMod;
    private User platformAdmin;
    private User recruiterUser;

    private Company companyA;
    private Company companyB;

    private CompanyVerificationCase caseA;
    private VerificationDocument docA;

    private String tokenOwnerA;
    private String tokenOwnerB;
    private String tokenReviewer;
    private String tokenAdmin;
    private String tokenRecruiter;

    @BeforeEach
    public void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        workflowConfigService.ensureDefaultWorkflowInitialized();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Company A & Owner A
        ownerA = userRepository.save(User.builder()
                .firstName("Alice")
                .lastName("Owner")
                .name("Alice Owner")
                .email("alice." + suffix + "@companya.com")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        companyA = companyRepository.save(Company.builder()
                .name("Alpha Corp " + suffix)
                .legalRegisteredName("Alpha Corp Private Limited")
                .businessRegistrationNo("U72200KA2021PTC" + suffix.toUpperCase())
                .country("India")
                .domain("alpha-" + suffix + ".com")
                .email(ownerA.getEmail())
                .verificationStatus("UNDER_REVIEW")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(ownerA)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 2. Company B & Owner B
        ownerB = userRepository.save(User.builder()
                .firstName("Bob")
                .lastName("Tenant")
                .name("Bob Tenant")
                .email("bob." + suffix + "@companyb.com")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Corp " + suffix)
                .legalRegisteredName("Beta Corp Private Limited")
                .businessRegistrationNo("U72200MH2021PTC" + suffix.toUpperCase())
                .country("India")
                .domain("beta-" + suffix + ".com")
                .email(ownerB.getEmail())
                .verificationStatus("UNDER_REVIEW")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(ownerB)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 3. Compliance Reviewer (MODERATOR)
        reviewerMod = userRepository.save(User.builder()
                .firstName("Mod")
                .lastName("Reviewer")
                .name("Compliance Reviewer")
                .email("reviewer." + suffix + "@hirr.internal")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .role(Role.MODERATOR)
                .active(true)
                .build());

        // 4. Platform Admin (ADMIN)
        platformAdmin = userRepository.save(User.builder()
                .firstName("Admin")
                .lastName("Platform")
                .name("Platform Admin")
                .email("admin." + suffix + "@hirr.internal")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .role(Role.ADMIN)
                .active(true)
                .build());

        // 5. Recruiter (No verification privileges)
        recruiterUser = userRepository.save(User.builder()
                .firstName("Rachel")
                .lastName("Recruiter")
                .name("Rachel Recruiter")
                .email("rachel." + suffix + "@companya.com")
                .password("$2a$10$abcdefghijklmnopqrstuv")
                .role(Role.RECRUITER)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // Tokens
        tokenOwnerA = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(ownerA));
        tokenOwnerB = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(ownerB));
        tokenReviewer = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(reviewerMod));
        tokenAdmin = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(platformAdmin));
        tokenRecruiter = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterUser));

        // Initialize verification case for Company A
        ActiveWorkflowCaseDto activeWf = stateMachineService.getActiveWorkflowForCompany(companyA.getId(), ownerA.getEmail());
        caseA = caseRepository.findById(activeWf.getCaseId()).orElseThrow();

        // Create a verification document for Company A
        docA = documentRepository.save(VerificationDocument.builder()
                .verificationCase(caseA)
                .documentType(VerificationDocumentType.CERTIFICATE_OF_INCORPORATION)
                .originalFileName("incorporation_cert.pdf")
                .mimeType("application/pdf")
                .fileData("DUMMY_PDF_CONTENT".getBytes())
                .fileSize(17L)
                .checksum("sha256dummyhash")
                .status(VerificationDocumentStatus.SUBMITTED)
                .validationStatus("CLEAN")
                .uploadedBy(ownerA)
                .uploadedAt(java.time.LocalDateTime.now())
                .build());
    }

    // =========================================================================
    // 1. AUTHENTICATION & TOKEN INTEGRITY TESTS
    // =========================================================================

    @Test
    @DisplayName("Negative: Anonymous request to protected overview is rejected (401 or 403)")
    public void testAnonymousAccessDenied() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/overview")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Negative: Invalid JWT token is rejected (401)")
    public void testInvalidTokenDenied() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/overview")
                        .header("Authorization", "Bearer invalid.jwt.token")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    // =========================================================================
    // 2. RESOURCE-LEVEL & TENANT ISOLATION TESTS (IDOR / BOLA PREVENTED)
    // =========================================================================

    @Test
    @DisplayName("Positive: Company Owner A can view their own company verification overview")
    public void testOwnerACanAccessOwnCompanyOverview() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/overview")
                        .header("Authorization", "Bearer " + tokenOwnerA)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.companyId", is(companyA.getId().intValue())));
    }

    @Test
    @DisplayName("Security: Owner B cannot access Company A verification data via query param (IDOR Blocked -> 403)")
    public void testCrossTenantAccessDenied_CompanyOwnerB_CannotAccess_CompanyA() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/overview")
                        .param("companyId", companyA.getId().toString())
                        .header("Authorization", "Bearer " + tokenOwnerB)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Security: Owner B cannot download Company A verification document (Object-Level Authorization -> 403)")
    public void testCrossTenantDocumentDownloadDenied() throws Exception {
        mockMvc.perform(get("/api/company-verification/documents/" + docA.getId() + "/download")
                        .header("Authorization", "Bearer " + tokenOwnerB))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // 3. ROLE SEPARATION & LEAST PRIVILEGE TESTS
    // =========================================================================

    @Test
    @DisplayName("Security: Company Owner cannot call reviewer/admin approval endpoint (Privilege Escalation Blocked -> 403)")
    public void testCompanyOwnerCannotApproveStage() throws Exception {
        StageReviewRequest reviewRequest = StageReviewRequest.builder()
                .notes("Self-approving by manipulating request")
                .build();

        mockMvc.perform(post("/api/admin/verifications/" + caseA.getId() + "/stages/BUSINESS_REGISTRATION/approve")
                        .header("Authorization", "Bearer " + tokenOwnerA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewRequest)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Security: Recruiter without verification privileges cannot access verification overview (403)")
    public void testRecruiterCannotAccessVerificationOverview() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/overview")
                        .header("Authorization", "Bearer " + tokenRecruiter)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // 4. REVIEWER (MODERATOR) VS ADMIN DECISION AUTHORITY
    // =========================================================================

    @Test
    @DisplayName("Reviewer: MODERATOR can access verification queue")
    public void testReviewerCanAccessQueue() throws Exception {
        mockMvc.perform(get("/api/admin/verifications")
                        .header("Authorization", "Bearer " + tokenReviewer)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));
    }

    @Test
    @DisplayName("Reviewer Security: MODERATOR cannot perform final stage approval (verification.decision.approve required -> 403)")
    public void testReviewerCannotPerformFinalApproval() throws Exception {
        StageReviewRequest reviewRequest = StageReviewRequest.builder()
                .notes("Reviewer attempting final sign-off")
                .build();

        mockMvc.perform(post("/api/admin/verifications/" + caseA.getId() + "/stages/BUSINESS_REGISTRATION/approve")
                        .header("Authorization", "Bearer " + tokenReviewer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewRequest)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin: Platform Admin with verification.decision.approve CAN approve stage")
    public void testAdminCanApproveStage() throws Exception {
        StageReviewRequest reviewRequest = StageReviewRequest.builder()
                .notes("Legitimate compliance approval by admin")
                .build();

        mockMvc.perform(post("/api/admin/verifications/" + caseA.getId() + "/stages/BUSINESS_REGISTRATION/approve")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));
    }

    @Test
    @DisplayName("Admin: Platform Admin can manage case reviewer assignment")
    public void testAdminCanAssignReviewer() throws Exception {
        AssignReviewerRequest assignRequest = AssignReviewerRequest.builder()
                .reviewerUserId(reviewerMod.getId())
                .notes("Assigned to compliance reviewer")
                .build();

        mockMvc.perform(post("/api/admin/verifications/" + caseA.getId() + "/assign")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));
    }

    // =========================================================================
    // 5. PERMISSIONS DISCOVERY & PERMISSION MATRIX ENDPOINTS
    // =========================================================================

    @Test
    @DisplayName("Permissions API: GET /api/v1/company-verification/permissions/effective returns caller effective permissions")
    public void testGetEffectivePermissions_CompanyOwner() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/permissions/effective")
                        .header("Authorization", "Bearer " + tokenOwnerA)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.email", is(ownerA.getEmail())))
                .andExpect(jsonPath("$.data.role", is("COMPANY_OWNER")))
                .andExpect(jsonPath("$.data.canSubmit", is(true)))
                .andExpect(jsonPath("$.data.canUploadDocuments", is(true)))
                .andExpect(jsonPath("$.data.canApprove", is(false)))
                .andExpect(jsonPath("$.data.permissions", hasItem("verification.application.submit")));
    }

    @Test
    @DisplayName("Permissions API: GET /api/v1/company-verification/permissions/effective returns reviewer flags")
    public void testGetEffectivePermissions_Reviewer() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/permissions/effective")
                        .header("Authorization", "Bearer " + tokenReviewer)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.role", is("MODERATOR")))
                .andExpect(jsonPath("$.data.isReviewer", is(true)))
                .andExpect(jsonPath("$.data.canApprove", is(false)))
                .andExpect(jsonPath("$.data.permissions", hasItem("verification.review.create")));
    }

    @Test
    @DisplayName("Matrix API: GET /api/v1/company-verification/permissions/matrix returns all 8 categories")
    public void testGetPermissionMatrix() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/permissions/matrix")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.permissionCategories", aMapWithSize(8)))
                .andExpect(jsonPath("$.data.permissionCategories", hasKey("A. Verification Access")))
                .andExpect(jsonPath("$.data.roleDefaults", hasKey("COMPANY_OWNER")))
                .andExpect(jsonPath("$.data.roleDefaults", hasKey("MODERATOR")))
                .andExpect(jsonPath("$.data.roleDefaults", hasKey("ADMIN")));
    }
}
