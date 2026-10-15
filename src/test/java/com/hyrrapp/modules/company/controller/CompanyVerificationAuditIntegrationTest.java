package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.ActiveWorkflowCaseDto;
import com.hyrrapp.modules.company.dto.StageReviewRequest;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.VerificationAuditService;
import com.hyrrapp.modules.company.service.VerificationDocumentService;
import com.hyrrapp.modules.company.service.VerificationStateMachineService;
import com.hyrrapp.modules.company.service.VerificationWorkflowConfigService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
public class CompanyVerificationAuditIntegrationTest {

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
    private VerificationAuditEventRepository auditEventRepository;

    @Autowired
    private VerificationAuditService auditService;

    @Autowired
    private VerificationDocumentService documentService;

    @Autowired
    private VerificationWorkflowConfigService workflowConfigService;

    @Autowired
    private VerificationStateMachineService stateMachineService;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private Company companyA;
    private Company companyB;
    private CompanyVerificationCase caseA;
    private CompanyVerificationCase caseB;

    private User ownerA;
    private User ownerB;
    private User reviewer;
    private User admin;
    private User regularUser;

    private String tokenOwnerA;
    private String tokenOwnerB;
    private String tokenReviewer;
    private String tokenAdmin;
    private String tokenRegularUser;

    @BeforeEach
    public void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        ownerA = userRepository.save(User.builder()
                .firstName("OwnerA").lastName("Corp")
                .name("Owner A")
                .email("ownera-" + suffix + "@companya.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true).build());

        ownerB = userRepository.save(User.builder()
                .firstName("OwnerB").lastName("Corp")
                .name("Owner B")
                .email("ownerb-" + suffix + "@companyb.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true).build());

        reviewer = userRepository.save(User.builder()
                .firstName("Compliance").lastName("Reviewer")
                .name("Compliance Reviewer")
                .email("reviewer-" + suffix + "@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.MODERATOR)
                .active(true).build());

        admin = userRepository.save(User.builder()
                .firstName("Platform").lastName("Admin")
                .name("Platform Admin")
                .email("admin-" + suffix + "@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.ADMIN)
                .active(true).build());

        regularUser = userRepository.save(User.builder()
                .firstName("Regular").lastName("User")
                .name("Regular User")
                .email("user-" + suffix + "@gmail.com")
                .password("encoded_pass")
                .role(Role.USER)
                .active(true).build());

        companyA = companyRepository.save(Company.builder()
                .name("Company Alpha " + suffix)
                .domain("companya-" + suffix + ".com")
                .legalRegisteredName("Alpha Technologies Inc.")
                .country("United States")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Company Beta " + suffix)
                .domain("companyb-" + suffix + ".com")
                .legalRegisteredName("Beta Systems Ltd.")
                .country("United States")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(ownerA).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB).user(ownerB).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());

        tokenOwnerA = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(ownerA));
        tokenOwnerB = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(ownerB));
        tokenReviewer = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(reviewer));
        tokenAdmin = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(admin));
        tokenRegularUser = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regularUser));

        ActiveWorkflowCaseDto wfA = stateMachineService.getActiveWorkflowForCompany(companyA.getId(), ownerA.getEmail());
        caseA = caseRepository.findById(wfA.getCaseId()).orElseThrow();

        ActiveWorkflowCaseDto wfB = stateMachineService.getActiveWorkflowForCompany(companyB.getId(), ownerB.getEmail());
        caseB = caseRepository.findById(wfB.getCaseId()).orElseThrow();
    }

    @AfterEach
    public void tearDown() {
        // Clean up documents and audit events for isolation
        try {
            documentRepository.deleteAll();
            auditEventRepository.deleteAll();
        } catch (Exception ignored) {}
    }

    @Test
    @DisplayName("Timeline API: Company Owner fetches own company activity timeline")
    public void testCompanyOwnerTimeline_Success() throws Exception {
        // Record a lifecycle event
        auditService.recordLifecycleEvent(caseA, "APPLICATION_SUBMITTED", "COMPANY_INFORMATION",
                "DRAFT", "UNDER_REVIEW", "Application submitted by owner", "Initial submission", ownerA);

        mockMvc.perform(get("/api/v1/company-verification/timeline")
                        .header("Authorization", "Bearer " + tokenOwnerA)
                        .param("companyId", companyA.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.content[0].action", is("APPLICATION_SUBMITTED")))
                .andExpect(jsonPath("$.data.content[0].isCompanyFacing", is(true)));
    }

    @Test
    @DisplayName("BOLA/IDOR Prevention: Company Owner B cannot access Company A timeline")
    public void testPreventCrossCompanyAuditAccess_IDOR() throws Exception {
        // Owner B attempts to query Company A's timeline by passing companyA.getId()
        mockMvc.perform(get("/api/v1/company-verification/timeline")
                        .header("Authorization", "Bearer " + tokenOwnerB)
                        .param("companyId", companyA.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        // Owner B attempts to query Company A's case timeline directly
        mockMvc.perform(get("/api/v1/company-verification/cases/" + caseA.getId() + "/timeline")
                        .header("Authorization", "Bearer " + tokenOwnerB)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Decision Snapshot: Approving stage captures immutable evidence snapshot with checksums")
    public void testDecisionSnapshotCapture_Approval() throws Exception {
        // 1. Upload an evidence document for case A
        MockMultipartFile file = new MockMultipartFile(
                "file", "tax_ein_cert.pdf", "application/pdf", "%PDF-1.4 test tax certificate data".getBytes(StandardCharsets.UTF_8));

        documentService.uploadDocument(caseA.getId(), VerificationDocumentType.TAX_REGISTRATION, file, null, ownerA.getEmail());

        // 2. Admin approves the stage
        StageReviewRequest reviewRequest = new StageReviewRequest();
        reviewRequest.setNotes("Verified against state incorporation database. Perfect match.");

        mockMvc.perform(post("/api/admin/verifications/" + caseA.getId() + "/stages/COMPANY_IDENTITY/approve")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewRequest)))
                .andExpect(status().isOk());

        // 3. Admin fetches decision snapshots
        mockMvc.perform(get("/api/admin/verifications/" + caseA.getId() + "/decisions")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].decisionType", is("STAGE_APPROVED")))
                .andExpect(jsonPath("$.data[0].decisionActor", is(admin.getEmail())))
                .andExpect(jsonPath("$.data[0].activeEvidenceDocuments", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].activeEvidenceDocuments[0].checksum", notNullValue()));
    }

    @Test
    @DisplayName("Field Change Tracking: Records before-and-after values for legal details")
    public void testFieldChangeHistoryTracking() throws Exception {
        auditService.recordFieldChange(caseA, "legalRegisteredName",
                "Alpha Technologies Inc.", "Alpha Technologies Global Corp.", ownerA, "Legal name change", true);

        mockMvc.perform(get("/api/admin/verifications/" + caseA.getId() + "/field-history")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.content[0].fieldName", is("legalRegisteredName")))
                .andExpect(jsonPath("$.data.content[0].previousValue", is("Alpha Technologies Inc.")))
                .andExpect(jsonPath("$.data.content[0].newValue", is("Alpha Technologies Global Corp.")));
    }

    @Test
    @DisplayName("Evidence History: Document upload and version replacement are tracked")
    public void testEvidenceHistoryVersionChain() throws Exception {
        // Upload v1
        MockMultipartFile file1 = new MockMultipartFile(
                "file", "cert_v1.pdf", "application/pdf", "%PDF-1.4 Initial incorporation certificate".getBytes(StandardCharsets.UTF_8));
        var doc1 = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, file1, null, ownerA.getEmail());

        // Replace with v2
        MockMultipartFile file2 = new MockMultipartFile(
                "file", "cert_v2.pdf", "application/pdf", "%PDF-1.4 Updated incorporation certificate with seal".getBytes(StandardCharsets.UTF_8));
        var doc2 = documentService.replaceDocument(doc1.getId(), file2, ownerA.getEmail());

        // Fetch evidence history
        mockMvc.perform(get("/api/v1/company-verification/cases/" + caseA.getId() + "/evidence-history")
                        .header("Authorization", "Bearer " + tokenOwnerA)
                        .param("documentId", doc2.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.currentVersion", is(2)))
                .andExpect(jsonPath("$.data.priorVersions", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("Privacy & Segregation: Internal notes and security alerts hidden from Company Owner")
    public void testPrivacyProtection_InternalNotesHiddenFromOwner() throws Exception {
        // Log an internal security audit event
        auditService.recordSecurityAudit(caseA, "UNAUTHORIZED_DOWNLOAD_ATTEMPT",
                "Blocked cross-company document access attempt", "DENIED", "IDOR prevention", "attacker@evil.com", 999L);

        // Log an internal reviewer note
        auditEventRepository.save(VerificationAuditEvent.builder()
                .verificationCase(caseA)
                .eventCategory("REVIEW")
                .action("NOTE_ADDED")
                .actorEmail("reviewer@compliance.com")
                .details("Suspected shell company structure. Flagged for risk officer.")
                .stage("COMPANY_IDENTITY")
                .isCompanyFacing(false)
                .build());

        // Company Owner queries timeline: should NOT contain internal notes or security events
        mockMvc.perform(get("/api/v1/company-verification/timeline")
                        .header("Authorization", "Bearer " + tokenOwnerA)
                        .param("companyId", companyA.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].eventCategory", not(hasItem("SECURITY"))))
                .andExpect(jsonPath("$.data.content[*].details", not(hasItem(containsString("Suspected shell company")))));
    }

    @Test
    @DisplayName("Admin Audit Search: Query audit events with category and outcome filters")
    public void testAdminAuditSearchAndFiltering() throws Exception {
        auditService.recordLifecycleEvent(caseA, "CASE_CREATED", "ONBOARDING", null, "CREATED", "Case initialized", null, admin);
        auditService.recordLifecycleEvent(caseA, "APPLICATION_SUBMITTED", "STAGE_1", "DRAFT", "SUBMITTED", "Submitted", null, ownerA);

        mockMvc.perform(get("/api/admin/verifications/audit/search")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .param("caseId", caseA.getId().toString())
                        .param("category", "LIFECYCLE")
                        .param("outcome", "SUCCESS")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.content[0].outcome", is("SUCCESS")));
    }

    @Test
    @DisplayName("Audit Export: Export case audit history as CSV and JSON")
    public void testAuditExport_JsonAndCsv() throws Exception {
        auditService.recordLifecycleEvent(caseA, "CASE_INITIALIZED", "GENERAL", null, "CREATED", "Export test", null, admin);

        // JSON export
        mockMvc.perform(get("/api/admin/verifications/" + caseA.getId() + "/audit/export?format=json")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        // CSV export
        mockMvc.perform(get("/api/admin/verifications/" + caseA.getId() + "/audit/export?format=csv")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Timestamp,EventCategory,Action")));
    }

    @Test
    @DisplayName("Immutability: Audit endpoints reject mutation and deletion attempts")
    public void testImmutability_NoUpdateOrDeleteEndpoints() throws Exception {
        // Attempting to DELETE or PUT to timeline endpoint returns 405 Method Not Allowed
        mockMvc.perform(delete("/api/v1/company-verification/timeline")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(put("/api/v1/company-verification/timeline")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    @DisplayName("No-op Change Detection: Identical field values do not generate audit records")
    public void testNoOpFieldUpdateDoesNotCreateAudit() {
        var result = auditService.recordFieldChange(caseA, "companyType", "LLC", "LLC", ownerA, "No-op save", true);
        assertNull(result, "No-op update must return null and not create an audit event");
    }

    @Test
    @DisplayName("Authorization Check: Reviewer without audit permission cannot access audit trail")
    public void testReviewerWithoutAuditPermissionDenied() throws Exception {
        mockMvc.perform(get("/api/admin/verifications/" + caseA.getId() + "/audit-trail")
                        .header("Authorization", "Bearer " + tokenRegularUser))
                .andExpect(status().isForbidden());
    }
}
