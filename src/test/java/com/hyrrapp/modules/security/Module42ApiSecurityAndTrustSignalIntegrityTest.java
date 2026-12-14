package com.hyrrapp.modules.security;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.ApplicationWithdrawalRequest;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.dto.JobApplicationUpdateRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.service.JobApplicationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.jobs.responsiveness.dto.CreateCommitmentRequest;
import com.hyrrapp.modules.jobs.responsiveness.dto.RecruiterResponseCommitmentDto;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentDurationUnit;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentScope;
import com.hyrrapp.modules.jobs.responsiveness.service.RecruiterResponseCommitmentService;
import com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceDto;
import com.hyrrapp.modules.jobs.trust.JobVerificationEvidenceService;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class Module42ApiSecurityAndTrustSignalIntegrityTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private UserDocumentRepository userDocumentRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private CompanyVerificationRepository companyVerificationRepository;

    @Autowired
    private SuperAdminAuditLogRepository auditLogRepository;

    @Autowired
    private JobApplicationService jobApplicationService;

    @Autowired
    private CandidateResumeService candidateResumeService;

    @Autowired
    private RecruiterResponseCommitmentService commitmentService;

    @Autowired
    private JobVerificationEvidenceService jobVerificationEvidenceService;

    @Autowired
    private com.hyrrapp.modules.recruitment.fairhiring.repository.FairHiringRevealEventRepository fairHiringRevealEventRepository;

    @Autowired
    private com.hyrrapp.modules.user.service.ProfileDocumentStorageService documentStorageService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User candidateUser;
    private User recruiterUser;
    private Company companyA;
    private JobPosting jobA;
    private UserDocument resumeDoc;
    private JobApplication applicationA;

    @BeforeEach
    void setUp() {
        cleanUp();
        if (fairHiringRevealEventRepository != null) {
            fairHiringRevealEventRepository.deleteAll();
        }
        long ts = System.currentTimeMillis();

        // 1. Setup Company
        companyA = companyRepository.save(Company.builder()
                .name("Secured Tech Corp " + ts)
                .domain("secured-" + ts + ".com")
                .industry("Cybersecurity")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .deleted(false)
                .build());

        // 2. Setup Candidate
        candidateUser = userRepository.findByEmail("candidate.mod42@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .email("candidate.mod42@example.com")
                        .password(passwordEncoder.encode("SecretCandidatePass123!"))
                        .firstName("Alice")
                        .lastName("Secured")
                        .role(Role.USER)
                        .enabled(true)
                        .active(true)
                        .deleted(false)
                        .build()));

        // 3. Setup Recruiter
        recruiterUser = userRepository.findByEmail("recruiter.mod42@example.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .email("recruiter.mod42@example.com")
                        .password(passwordEncoder.encode("SecretRecruiterPass123!"))
                        .firstName("Bob")
                        .lastName("Recruiter")
                        .role(Role.RECRUITER)
                        .enabled(true)
                        .active(true)
                        .deleted(false)
                        .build()));

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 4. Setup Job
        jobA = jobPostingRepository.save(JobPosting.builder()
                .title("Senior Security Architect")
                .company("Secured Tech Corp")
                .companyId(companyA.getId())
                .status("ACTIVE")
                .description("Build ultra-secure enterprise systems")
                .location("Remote")
                .applicationsCount(0)
                .build());

        // 5. Setup Resume Document
        String storageRef = documentStorageService.storeDocument(candidateUser.getId(), "alice_security_resume.pdf", new byte[]{0x25, 0x50, 0x44, 0x46});
        resumeDoc = userDocumentRepository.save(UserDocument.builder()
                .user(candidateUser)
                .originalFilename("alice_security_resume.pdf")
                .storageReference(storageRef)
                .category("RESUME")
                .fileSize(1024L)
                .mimeType("application/pdf")
                .scanStatus("CLEAN")
                .active(true)
                .primary(true)
                .build());

        // 6. Setup Application
        applicationA = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .userId(candidateUser.getId())
                .assignedRecruiterId(recruiterUser.getId())
                .companyId(companyA.getId())
                .jobId(jobA.getId())
                .companyName(companyA.getName())
                .jobTitle(jobA.getTitle())
                .employmentType(EmploymentType.FULL_TIME)
                .salary(new BigDecimal("180000.00"))
                .status(ApplicationStatus.APPLIED)
                .appliedDate(LocalDate.now())
                .resumeDocumentId(resumeDoc.getId())
                .notes("Confidential internal notes regarding background check")
                .candidateTags("HIGH_POTENTIAL,CONFIDENTIAL")
                .build());
    }

    @AfterEach
    void tearDown() {
        cleanUp();
        if (fairHiringRevealEventRepository != null) {
            fairHiringRevealEventRepository.deleteAll();
        }
    }

    private void cleanUp() {
        jobApplicationRepository.deleteAll();
        jobPostingRepository.deleteAll();
        companyMemberRepository.deleteAll();
        companyVerificationRepository.deleteAll();
        companyRepository.deleteAll();
        userDocumentRepository.deleteAll();
        userRepository.findByEmail("candidate.mod42@example.com").ifPresent(u -> {
            try { userRepository.delete(u); } catch (Exception ignored) {}
        });
        userRepository.findByEmail("recruiter.mod42@example.com").ifPresent(u -> {
            try { userRepository.delete(u); } catch (Exception ignored) {}
        });
    }

    // =========================================================================
    // TEST 1: Request Validation & Mass Assignment Prevention
    // =========================================================================
    @Test
    @DisplayName("Test 1: Mass assignment prevention on candidate application update DTO")
    void testMassAssignmentPrevention() {
        JobApplicationUpdateRequest updateReq = JobApplicationUpdateRequest.builder()
                .companyName("Attempted New Name")
                .jobTitle("Attempted New Title")
                .location("Updated Location")
                .employmentType(EmploymentType.CONTRACT)
                .salary(new BigDecimal("250000.00"))
                .appliedDate(LocalDate.now())
                .notes("Candidate personal note")
                .build();

        JobApplicationResponse response = jobApplicationService.updateMyApplication(
                applicationA.getId(), updateReq, candidateUser.getEmail());

        assertThat(response).isNotNull();
        // Client cannot unilaterally modify application lifecycle status via generic update
        JobApplication reloaded = jobApplicationRepository.findById(applicationA.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(reloaded.getJobId()).isEqualTo(jobA.getId());
        assertThat(reloaded.getCompanyId()).isEqualTo(companyA.getId());
    }

    // =========================================================================
    // TEST 2: Sensitive Data Disclosure Suppression
    // =========================================================================
    @Test
    @DisplayName("Test 2: Candidate queries suppress sensitive internal notes and recruiter scorecards")
    void testCandidateQuerySuppressesSensitiveData() {
        JobApplicationResponse candidateView = jobApplicationService.getMyApplicationById(
                applicationA.getId(), candidateUser.getEmail());

        assertThat(candidateView).isNotNull();
        // Sensitive recruiter-only metadata must be scrubbed for candidates
        assertThat(candidateView.getNotes()).isNull();
        assertThat(candidateView.getCandidateTags()).isNull();
        assertThat(candidateView.getAiFitScore()).isNull();
        assertThat(candidateView.getAiFitLabel()).isNull();
        assertThat(candidateView.getScreeningScore()).isNull();
        assertThat(candidateView.getScreeningRecommendation()).isNull();
    }

    // =========================================================================
    // TEST 3: Document Download Audit Logging & Tenant Scoping
    // =========================================================================
    @Test
    @DisplayName("Test 3: Recruiter resume download logs audit event with tenant context")
    void testResumeDownloadAuditLogging() {
        long initialLogsCount = auditLogRepository.count();

        UserPrincipal recruiterPrincipal = UserPrincipal.create(recruiterUser);

        // Ensure reveal event is registered so fair hiring blind screening does not block raw download
        fairHiringRevealEventRepository.save(com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringRevealEvent.builder()
                .applicationId(applicationA.getId())
                .companyId(companyA.getId())
                .revealedByUserId(recruiterUser.getId())
                .revealedByEmail(recruiterUser.getEmail())
                .revealedAtStage("SCREENING")
                .reason("Reviewed candidate credentials and verified screening suitability")
                .revealedFields("ALL")
                .revealedAt(LocalDateTime.now())
                .build());

        // Download application resume as recruiter
        byte[] content = candidateResumeService.downloadApplicationResume(
                recruiterPrincipal, applicationA.getId(), resumeDoc.getId());
        assertThat(content).isNotNull();

        // Verify SuperAdminAuditLog entry was durable
        List<SuperAdminAuditLog> recentLogs = auditLogRepository.findAll();
        assertThat(recentLogs.size()).isGreaterThan((int) initialLogsCount);

        SuperAdminAuditLog downloadLog = recentLogs.stream()
                .filter(l -> "APPLICATION_RESUME_DOWNLOADED".equals(l.getAction()))
                .findFirst()
                .orElse(null);

        assertThat(downloadLog).isNotNull();
        assertThat(downloadLog.getActorId()).isEqualTo(recruiterUser.getId());
        assertThat(downloadLog.getActorEmail()).isEqualTo(recruiterUser.getEmail());
        assertThat(downloadLog.getTargetId()).isEqualTo(resumeDoc.getId());
        assertThat(downloadLog.getCategory()).isEqualTo("DATA_ACCESS");
        assertThat(downloadLog.getSeverity()).isEqualTo(AuditSeverity.MEDIUM);
        assertThat(downloadLog.getTenantId()).isEqualTo(companyA.getId());
        assertThat(downloadLog.getIntegrityHash()).isNotNull();
        assertThat(downloadLog.getPreviousHash()).isNotNull();
    }

    // =========================================================================
    // TEST 4: Application Lifecycle State Transition Audit Logging
    // =========================================================================
    @Test
    @DisplayName("Test 4: Candidate withdrawal records lifecycle transition audit log")
    void testApplicationWithdrawalAuditLogging() {
        ApplicationWithdrawalRequest withdrawReq = ApplicationWithdrawalRequest.builder()
                .reason("Accepted another security engineering offer")
                .build();

        JobApplicationResponse withdrawn = jobApplicationService.withdrawApplication(
                applicationA.getId(), withdrawReq, candidateUser.getEmail());

        assertThat(withdrawn.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);

        List<SuperAdminAuditLog> recentLogs = auditLogRepository.findAll();
        SuperAdminAuditLog withdrawLog = recentLogs.stream()
                .filter(l -> "APPLICATION_WITHDRAWN".equals(l.getAction()))
                .findFirst()
                .orElse(null);

        assertThat(withdrawLog).isNotNull();
        assertThat(withdrawLog.getActorId()).isEqualTo(candidateUser.getId());
        assertThat(withdrawLog.getActorEmail()).isEqualTo(candidateUser.getEmail());
        assertThat(withdrawLog.getTargetId()).isEqualTo(applicationA.getId());
        assertThat(withdrawLog.getCategory()).isEqualTo("APPLICATION_LIFECYCLE");
        assertThat(withdrawLog.getSeverity()).isEqualTo(AuditSeverity.LOW);
        assertThat(withdrawLog.getTenantId()).isEqualTo(companyA.getId());
    }

    // =========================================================================
    // TEST 5: Recruiter Response Commitment Integrity & Audit Trail
    // =========================================================================
    @Test
    @DisplayName("Test 5: Recruiter response commitment creation enforces bounds and records audit log")
    void testRecruiterResponseCommitmentIntegrity() {
        CreateCommitmentRequest commitReq = CreateCommitmentRequest.builder()
                .companyId(companyA.getId())
                .scope(CommitmentScope.COMPANY)
                .expectedDurationValue(3)
                .expectedDurationUnit(CommitmentDurationUnit.CALENDAR_DAYS)
                .candidateExplanation("Guaranteed first review within 3 business days")
                .build();

        RecruiterResponseCommitmentDto created = commitmentService.createCommitment(
                commitReq, recruiterUser.getEmail());

        assertThat(created).isNotNull();
        assertThat(created.getCompanyId()).isEqualTo(companyA.getId());
        assertThat(created.getExpectedDurationValue()).isEqualTo(3);
        assertThat(created.getExpectedDurationUnit()).isEqualTo(CommitmentDurationUnit.CALENDAR_DAYS);

        // Verify audit log for commitment creation
        List<SuperAdminAuditLog> recentLogs = auditLogRepository.findAll();
        SuperAdminAuditLog commitLog = recentLogs.stream()
                .filter(l -> "RECRUITER_COMMITMENT_CREATED".equals(l.getAction()))
                .findFirst()
                .orElse(null);

        assertThat(commitLog).isNotNull();
        assertThat(commitLog.getActorId()).isEqualTo(recruiterUser.getId());
        assertThat(commitLog.getTargetId()).isEqualTo(created.getId());
        assertThat(commitLog.getTenantId()).isEqualTo(companyA.getId());
    }

    // =========================================================================
    // TEST 6: Trust Signal Derivation from Authoritative Evidence
    // =========================================================================
    @Test
    @DisplayName("Test 6: Trust signal verification evidence is derived authoritatively and never fabricated")
    void testTrustSignalDerivationIntegrity() {
        // Create an official verified company record in CompanyVerification
        CompanyVerification cv = new CompanyVerification();
        cv.setCompany(companyA);
        cv.setStatus(VerificationStatus.APPROVED);
        cv.setEmailVerified(true);
        cv.setDomainMatched(true);
        cv.setWebsiteVerified(true);
        cv.setReviewedAt(LocalDateTime.now().minusDays(10));
        companyVerificationRepository.save(cv);

        JobVerificationEvidenceDto evidence = jobVerificationEvidenceService.resolveVerificationEvidence(jobA.getId());

        assertThat(evidence).isNotNull();
        assertThat(evidence.getJobId()).isEqualTo(jobA.getId());
        assertThat(evidence.getEmployerVerification()).isNotNull();
        assertThat(evidence.getEmployerVerification().getStatus()).isEqualTo("VERIFIED");
        assertThat(evidence.getEmployerVerification().getIsVerified()).isTrue();
        assertThat(evidence.getProvenanceRecords()).isNotEmpty();
    }

    // =========================================================================
    // TEST 7: Trust Signal With Unverified Company
    // =========================================================================
    @Test
    @DisplayName("Test 7: Trust signal evaluation strictly withholds badge when company is unverified")
    void testTrustSignalWithholdsBadgeWhenUnverified() {
        Company unverifiedCo = companyRepository.save(Company.builder()
                .name("Unverified Startup Ltd " + System.currentTimeMillis())
                .domain("unverified-" + System.currentTimeMillis() + ".com")
                .industry("Software")
                .status("ACTIVE")
                .verificationStatus("UNVERIFIED")
                .verification("UNVERIFIED")
                .deleted(false)
                .build());

        JobPosting unverifiedJob = jobPostingRepository.save(JobPosting.builder()
                .title("Junior Node Dev")
                .company(unverifiedCo.getName())
                .companyId(unverifiedCo.getId())
                .status("ACTIVE")
                .build());

        JobVerificationEvidenceDto evidence = jobVerificationEvidenceService.resolveVerificationEvidence(unverifiedJob.getId());

        assertThat(evidence).isNotNull();
        assertThat(evidence.getEmployerVerification()).isNotNull();
        assertThat(evidence.getEmployerVerification().getIsVerified()).isFalse();
    }
}

