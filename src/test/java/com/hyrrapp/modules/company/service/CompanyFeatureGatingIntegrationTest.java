package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyAccessPolicyDto;
import com.hyrrapp.modules.company.dto.CorrectionRequirementsResponse;
import com.hyrrapp.modules.company.dto.VerificationDocumentResponse;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationChangeRequestRepository;
import com.hyrrapp.modules.company.repository.VerificationDocumentRepository;
import com.hyrrapp.modules.integration.model.OwnershipViolationException;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.IntegrationOwnershipService;
import com.hyrrapp.modules.recruiter.controller.RecruiterController;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class CompanyFeatureGatingIntegrationTest {

    @Autowired
    private CompanyAccessPolicyService accessPolicyService;

    @Autowired
    private VerificationDocumentService documentService;

    @Autowired
    private CompanyVerificationContractService contractService;

    @Autowired
    private RecruiterController recruiterController;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository memberRepository;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private VerificationDocumentRepository documentRepository;

    @Autowired
    private VerificationChangeRequestRepository changeRequestRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private IntegrationOwnershipService integrationOwnershipService;

    private User ownerA;
    private User adminA;
    private User recruiterA;
    private User outsiderB;
    private User complianceReviewer;

    private Company pendingCompanyA;
    private Company approvedCompany;
    private Company suspendedCompany;
    private Company deletedCompany;

    private CompanyVerificationCase caseA;

    @BeforeEach
    public void setup() {
        ownerA = userRepository.save(User.builder()
                .firstName("OwnerA").lastName("Smith").name("Owner A")
                .email("owner-a-" + UUID.randomUUID() + "@test.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        adminA = userRepository.save(User.builder()
                .firstName("AdminA").lastName("Jones").name("Admin A")
                .email("admin-a-" + UUID.randomUUID() + "@test.com")
                .password("hash").role(Role.COMPANY_ADMIN).active(true).build());

        recruiterA = userRepository.save(User.builder()
                .firstName("RecruiterA").lastName("Taylor").name("Recruiter A")
                .email("recruiter-a-" + UUID.randomUUID() + "@test.com")
                .password("hash").role(Role.RECRUITER).active(true).build());

        outsiderB = userRepository.save(User.builder()
                .firstName("OutsiderB").lastName("Brown").name("Outsider B")
                .email("outsider-b-" + UUID.randomUUID() + "@test.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        complianceReviewer = userRepository.save(User.builder()
                .firstName("Compliance").lastName("Officer").name("Compliance Officer")
                .email("reviewer-" + UUID.randomUUID() + "@hirr.com")
                .password("hash").role(Role.ADMIN).active(true).build());

        // Pending Company A
        pendingCompanyA = companyRepository.save(Company.builder()
                .name("Acme Corp")
                .legalRegisteredName("Acme Corporation Pvt Ltd")
                .domain("acme-" + UUID.randomUUID().toString().substring(0, 5) + ".com")
                .status("UNDER_VERIFICATION")
                .verificationStatus("UNDER_REVIEW")
                .build());

        caseA = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-CASE-" + UUID.randomUUID().toString().substring(0, 8))
                .company(pendingCompanyA)
                .ownerUser(ownerA)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .currentStage(VerificationStageType.DOCUMENT_VERIFICATION)
                .build());

        memberRepository.save(CompanyMember.builder()
                .company(pendingCompanyA).user(ownerA).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());
        memberRepository.save(CompanyMember.builder()
                .company(pendingCompanyA).user(adminA).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build());
        memberRepository.save(CompanyMember.builder()
                .company(pendingCompanyA).user(recruiterA).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build());

        // Approved Company
        approvedCompany = companyRepository.save(Company.builder()
                .name("Approved Enterprise")
                .legalRegisteredName("Approved Enterprise Inc")
                .domain("approved-" + UUID.randomUUID().toString().substring(0, 5) + ".com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        memberRepository.save(CompanyMember.builder()
                .company(approvedCompany).user(ownerA).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());

        // Suspended Company (previously verified)
        suspendedCompany = companyRepository.save(Company.builder()
                .name("Suspended Tech")
                .legalRegisteredName("Suspended Tech LLC")
                .domain("suspended-" + UUID.randomUUID().toString().substring(0, 5) + ".com")
                .status("SUSPENDED")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        memberRepository.save(CompanyMember.builder()
                .company(suspendedCompany).user(ownerA).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());

        // Deleted Company
        deletedCompany = companyRepository.save(Company.builder()
                .name("Deleted Co")
                .legalRegisteredName("Deleted Co")
                .domain("deleted-" + UUID.randomUUID().toString().substring(0, 5) + ".com")
                .status("DELETED")
                .deleted(true)
                .verificationStatus("APPROVED")
                .build());

        memberRepository.save(CompanyMember.builder()
                .company(deletedCompany).user(ownerA).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());

        // Company B for Outsider B
        Company companyB = companyRepository.save(Company.builder()
                .name("Company B")
                .legalRegisteredName("Company B Ltd")
                .domain("comp-b-" + UUID.randomUUID().toString().substring(0, 5) + ".com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .build());

        memberRepository.save(CompanyMember.builder()
                .company(companyB).user(outsiderB).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());
    }

    @AfterEach
    public void cleanup() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(User user) {
        UserPrincipal principal = UserPrincipal.create(user);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("Scenario 1: Authenticated owner with active membership can access verification portal and evaluated policy")
    public void testOwnerCanAccessVerificationPortalAndPolicy() {
        authenticate(ownerA);

        accessPolicyService.enforceVerificationAccess(pendingCompanyA.getId(), ownerA.getEmail());

        CompanyAccessPolicyDto policy = accessPolicyService.evaluateCompanyAccess(pendingCompanyA.getId(), ownerA.getEmail());
        assertNotNull(policy);
        assertTrue(policy.isPortalAccessGranted());
        assertFalse(policy.isRecruitmentAccessGranted());
        assertEquals("UNDER_REVIEW", policy.getVerificationStatus());
        assertNotNull(policy.getPermittedActions());
        assertTrue(policy.getPermittedActions().contains("VIEW_VERIFICATION_STATUS"));
        assertNotNull(policy.getRestrictedCapabilities());
        assertTrue(policy.getRestrictedCapabilities().containsKey("POST_JOBS"));
        assertNotNull(policy.getNextRequiredAction());
    }

    @Test
    @DisplayName("Scenario 2: Authenticated company admin can access verification portal management")
    public void testAdminCanAccessVerificationPortal() {
        authenticate(adminA);

        accessPolicyService.enforceVerificationAccess(pendingCompanyA.getId(), adminA.getEmail());
        CompanyAccessPolicyDto policy = accessPolicyService.evaluateCompanyAccess(pendingCompanyA.getId(), adminA.getEmail());
        assertNotNull(policy);
        assertTrue(policy.isPortalAccessGranted());
        assertTrue(policy.isEvidenceUploadGranted());
    }

    @Test
    @DisplayName("Scenario 3: Non-member cannot access company verification portal")
    public void testNonMemberCannotAccessVerificationPortal() {
        authenticate(outsiderB);

        assertThrows(UnauthorizedException.class, () ->
                accessPolicyService.enforceVerificationAccess(pendingCompanyA.getId(), outsiderB.getEmail()));

        assertThrows(UnauthorizedException.class, () ->
                accessPolicyService.evaluateCompanyAccess(pendingCompanyA.getId(), outsiderB.getEmail()));
    }

    @Test
    @DisplayName("Scenario 4: Revoked member cannot access protected verification resources")
    public void testRevokedMemberCannotAccessVerificationPortal() {
        CompanyMember member = memberRepository.findByCompanyIdAndUserId(pendingCompanyA.getId(), adminA.getId()).orElseThrow();
        member.setStatus(CompanyMemberStatus.REMOVED);
        memberRepository.save(member);

        authenticate(adminA);

        assertThrows(UnauthorizedException.class, () ->
                accessPolicyService.enforceVerificationAccess(pendingCompanyA.getId(), adminA.getEmail()));
    }

    @Test
    @DisplayName("Scenario 5: Suspended member cannot access protected verification resources")
    public void testSuspendedMemberCannotAccessVerificationPortal() {
        CompanyMember member = memberRepository.findByCompanyIdAndUserId(pendingCompanyA.getId(), adminA.getId()).orElseThrow();
        member.setStatus(CompanyMemberStatus.SUSPENDED);
        memberRepository.save(member);

        authenticate(adminA);

        assertThrows(UnauthorizedException.class, () ->
                accessPolicyService.enforceVerificationAccess(pendingCompanyA.getId(), adminA.getEmail()));
    }

    @Test
    @DisplayName("Scenario 6: Inactive user cannot access verification portal")
    public void testInactiveUserCannotAccessVerificationPortal() {
        ownerA.setActive(false);
        userRepository.save(ownerA);

        authenticate(ownerA);

        assertThrows(UnauthorizedException.class, () ->
                accessPolicyService.enforceVerificationAccess(pendingCompanyA.getId(), ownerA.getEmail()));
    }

    @Test
    @DisplayName("Scenario 7: Recruiter role cannot access verification management or legal documents")
    public void testRecruiterCannotAccessVerificationPortalOrDocuments() {
        authenticate(recruiterA);

        // Portal management restriction
        RuntimeException portalDenial = assertThrows(RuntimeException.class, () ->
                accessPolicyService.enforceVerificationAccess(pendingCompanyA.getId(), recruiterA.getEmail()));
        assertTrue(portalDenial instanceof UnauthorizedException
                        || portalDenial instanceof org.springframework.security.access.AccessDeniedException,
                "Recruiter access must be denied by the verification portal policy");

        // Document access restriction
        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentsForCase(caseA.getId(), recruiterA.getEmail()));
    }

    @Test
    @DisplayName("Scenario 8: Cross-company IDOR prevention: User B cannot view Company A's verification documents")
    public void testCrossCompanyDocumentAccessBlocked() {
        authenticate(outsiderB);

        MockMultipartFile validPdf = new MockMultipartFile("file", "certificate.pdf", "application/pdf", "Valid Content".getBytes());

        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf, outsiderB.getEmail()));

        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentsForCase(caseA.getId(), outsiderB.getEmail()));
    }

    @Test
    @DisplayName("Scenario 9: Cross-company IDOR prevention: User B cannot access Company A's correction requirements")
    public void testCrossCompanyCorrectionRequirementsBlocked() {
        authenticate(outsiderB);

        assertThrows(AccessDeniedException.class, () ->
                contractService.getCorrectionRequirements(pendingCompanyA.getId(), outsiderB.getEmail()));
    }

    @Test
    @DisplayName("Scenario 10: Pending company cannot access recruiting capabilities")
    public void testPreApprovalRecruitingAccessBlocked() {
        authenticate(ownerA);

        assertThrows(BadRequestException.class, () ->
                accessPolicyService.enforceRecruitmentAccess(pendingCompanyA.getId()));

        assertThrows(BadRequestException.class, () ->
                accessPolicyService.enforceRecruitmentAccess(pendingCompanyA.getId(), ownerA.getEmail(), "CREATE_JOB"));
    }

    @Test
    @DisplayName("Scenario 11: Alternate recruiter endpoint (/api/recruiter/jobs) blocks job creation for pending company")
    public void testRecruiterEndpointBlocksPendingCompany() {
        authenticate(ownerA);
        UserPrincipal principal = UserPrincipal.create(ownerA);

        JobPosting job = JobPosting.builder()
                .title("Software Engineer")
                .companyId(pendingCompanyA.getId())
                .build();

        assertThrows(BadRequestException.class, () ->
                recruiterController.createJob(job, principal));
    }

    @Test
    @DisplayName("Recruiter job creation ignores a client supplied applications count")
    public void testRecruiterJobCreationInitializesApplicationsCountToZero() {
        authenticate(ownerA);
        UserPrincipal principal = UserPrincipal.create(ownerA);
        JobPosting request = JobPosting.builder()
                .title("Counter integrity test")
                .description("Job description for counter integrity test")
                .companyId(approvedCompany.getId())
                .applicationsCount(87)
                .build();

        recruiterController.createJob(request, principal);

        JobPosting saved = jobPostingRepository.findAll().stream()
                .filter(job -> "Counter integrity test".equals(job.getTitle()))
                .findFirst().orElseThrow();
        assertEquals(0, saved.getApplicationsCount());
    }

    @Test
    @DisplayName("Recruiter job update preserves the server maintained applications count")
    public void testRecruiterJobUpdatePreservesApplicationsCount() {
        authenticate(ownerA);
        UserPrincipal principal = UserPrincipal.create(ownerA);
        JobPosting existing = jobPostingRepository.save(JobPosting.builder()
                .title("Existing counter job")
                .company("Approved Enterprise")
                .companyId(approvedCompany.getId())
                .applicationsCount(12)
                .status("ACTIVE")
                .build());
        JobPosting request = JobPosting.builder()
                .title("Updated counter job")
                .applicationsCount(999)
                .build();

        recruiterController.updateJob(existing.getId(), request, principal);

        assertEquals(12, jobPostingRepository.findById(existing.getId()).orElseThrow().getApplicationsCount());
    }

    @Test
    @DisplayName("Scenario 12: Recruiter pipeline and applications endpoints block pending company")
    public void testRecruiterEndpointsBlockApplicationsAndPipeline() {
        authenticate(ownerA);
        UserPrincipal principal = UserPrincipal.create(ownerA);

        assertThrows(BadRequestException.class, () ->
                recruiterController.getApplications(pendingCompanyA.getId(), 0, 10, null, principal));

        assertThrows(BadRequestException.class, () ->
                recruiterController.getPipelineStats(pendingCompanyA.getId(), principal));

        assertThrows(BadRequestException.class, () ->
                recruiterController.getInterviews(pendingCompanyA.getId(), 0, 10, principal));
    }

    @Test
    @DisplayName("Scenario 13: Company approval enables authorized recruiting features")
    public void testApprovedCompanyRecruitmentAllowed() {
        authenticate(ownerA);

        assertDoesNotThrow(() ->
                accessPolicyService.enforceRecruitmentAccess(approvedCompany.getId()));

        assertDoesNotThrow(() ->
                accessPolicyService.enforceRecruitmentAccess(approvedCompany.getId(), ownerA.getEmail(), "CREATE_JOB"));

        CompanyAccessPolicyDto policy = accessPolicyService.evaluateCompanyAccess(approvedCompany.getId(), ownerA.getEmail());
        assertTrue(policy.isRecruitmentAccessGranted());
        assertEquals("ALLOWED", policy.getFeatureStatus().get("POST_JOBS"));
    }

    @Test
    @DisplayName("Scenario 14: Suspended company remains restricted after prior approval")
    public void testSuspendedCompanyRemainsRestricted() {
        authenticate(ownerA);

        assertThrows(BadRequestException.class, () ->
                accessPolicyService.enforceRecruitmentAccess(suspendedCompany.getId()));

        assertThrows(UnauthorizedException.class, () ->
                accessPolicyService.enforceVerificationAccess(suspendedCompany.getId(), ownerA.getEmail()));
    }

    @Test
    @DisplayName("Scenario 15: Deleted company remains restricted even if marked approved")
    public void testDeletedCompanyRemainsRestricted() {
        authenticate(ownerA);

        assertThrows(BadRequestException.class, () ->
                accessPolicyService.enforceRecruitmentAccess(deletedCompany.getId()));

        assertThrows(UnauthorizedException.class, () ->
                accessPolicyService.enforceVerificationAccess(deletedCompany.getId(), ownerA.getEmail()));
    }

    @Test
    @DisplayName("Scenario 16: Restricted integration capabilities are blocked for pending company")
    public void testRestrictedIntegrationsBlockedForPendingCompany() {
        authenticate(ownerA);
        UserPrincipal principal = UserPrincipal.create(ownerA);

        IntegrationInstance instance = IntegrationInstance.builder()
                .id(999L)
                .scope(IntegrationScope.COMPANY)
                .companyId(pendingCompanyA.getId())
                .providerId("greenhouse-ats")
                .status(IntegrationLifecycleState.NOT_CONFIGURED)
                .build();

        assertThrows(OwnershipViolationException.class, () ->
                integrationOwnershipService.verifyAccess(principal, instance, IntegrationCapability.ADD_INTEGRATION));
    }

    @Test
    @DisplayName("Scenario 17: Reviewer personal identity is sanitized for company users in correction requirements")
    public void testReviewerEmailSanitization() {
        changeRequestRepository.save(VerificationChangeRequest.builder()
                .verificationCase(caseA)
                .stageType(VerificationStageType.DOCUMENT_VERIFICATION)
                .category("DOCUMENT_EVIDENCE")
                .requestedBy(complianceReviewer)
                .reason("Certificate seal is blurry")
                .requiredAction("Please re-upload a clear scanned PDF")
                .status("PENDING")
                .build());

        authenticate(ownerA);

        List<CorrectionRequirementsResponse> requirements = contractService.getCorrectionRequirements(pendingCompanyA.getId(), ownerA.getEmail());
        assertFalse(requirements.isEmpty());
        CorrectionRequirementsResponse req = requirements.get(0);
        assertEquals("Hirr Compliance Team", req.getRequestedBy(), "Reviewer private email must be scrubbed");
        assertFalse(req.getRequestedBy().contains("@"), "Personal email address must not be disclosed");
    }
}
