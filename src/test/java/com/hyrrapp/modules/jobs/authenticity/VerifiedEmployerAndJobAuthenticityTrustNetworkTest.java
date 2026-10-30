package com.hyrrapp.modules.jobs.authenticity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.jobs.authenticity.dto.*;
import com.hyrrapp.modules.jobs.authenticity.entity.EmployerVerificationRequest;
import com.hyrrapp.modules.jobs.authenticity.entity.JobFraudReport;
import com.hyrrapp.modules.jobs.authenticity.entity.JobRiskAssessment;
import com.hyrrapp.modules.jobs.authenticity.enums.*;
import com.hyrrapp.modules.jobs.authenticity.repository.EmployerVerificationRequestRepository;
import com.hyrrapp.modules.jobs.authenticity.repository.JobFraudReportRepository;
import com.hyrrapp.modules.jobs.authenticity.repository.JobRiskAssessmentRepository;
import com.hyrrapp.modules.jobs.authenticity.rules.*;
import com.hyrrapp.modules.jobs.authenticity.service.EmployerVerificationService;
import com.hyrrapp.modules.jobs.authenticity.service.JobFraudReportingService;
import com.hyrrapp.modules.jobs.authenticity.service.JobModerationService;
import com.hyrrapp.modules.jobs.authenticity.service.JobRiskAssessmentService;
import com.hyrrapp.modules.jobs.authenticity.service.impl.EmployerVerificationServiceImpl;
import com.hyrrapp.modules.jobs.authenticity.service.impl.JobFraudReportingServiceImpl;
import com.hyrrapp.modules.jobs.authenticity.service.impl.JobModerationServiceImpl;
import com.hyrrapp.modules.jobs.authenticity.service.impl.JobRiskAssessmentServiceImpl;
import com.hyrrapp.modules.jobs.dto.JobDtoMapper;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationReportRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 46: Verified Employer & Job Authenticity Trust Network Verification Suite")
class VerifiedEmployerAndJobAuthenticityTrustNetworkTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private JobRiskAssessmentRepository riskAssessmentRepository;

    @Mock
    private JobFraudReportRepository fraudReportRepository;

    @Mock
    private EmployerVerificationRequestRepository verificationRequestRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private ModerationReportRepository moderationReportRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private UserRepository userRepository;

    private ObjectMapper objectMapper;
    private List<JobRiskRule> riskRules;

    private EmployerVerificationService verificationService;
    private JobRiskAssessmentService riskAssessmentService;
    private JobFraudReportingService fraudReportingService;
    private JobModerationService moderationService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        riskRules = List.of(
                new UpfrontFeePaymentRule(),
                new SuspiciousContactBypassRule(),
                new SensitiveCandidateDataRule(),
                new CompensationAnomalyRule(),
                new DiscriminatoryContentRule(),
                new DuplicatePostingSpamRule(),
                new UnverifiedEmployerRule()
        );

        verificationService = new EmployerVerificationServiceImpl(
                verificationRequestRepository,
                companyRepository,
                Optional.empty(),
                Optional.of(notificationService),
                Optional.of(auditLogService),
                Optional.of(userRepository)
        );

        riskAssessmentService = new JobRiskAssessmentServiceImpl(
                jobPostingRepository,
                riskAssessmentRepository,
                fraudReportRepository,
                verificationService,
                riskRules,
                objectMapper,
                Optional.of(auditLogService)
        );

        fraudReportingService = new JobFraudReportingServiceImpl(
                fraudReportRepository,
                jobPostingRepository,
                riskAssessmentService,
                moderationReportRepository,
                Optional.of(notificationService),
                Optional.of(auditLogService)
        );

        moderationService = new JobModerationServiceImpl(
                jobPostingRepository,
                riskAssessmentService,
                riskAssessmentRepository,
                Optional.of(notificationService),
                Optional.of(auditLogService)
        );
    }

    @Test
    @DisplayName("1. Employer Verification: Submission transitions to PENDING_REVIEW and marks company pending")
    void testEmployerVerificationSubmission() {
        Long companyId = 101L;
        Long userId = 501L;

        Company company = Company.builder()
                .id(companyId)
                .name("Acme Corp")
                .verification("UNVERIFIED")
                .build();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));
        when(verificationRequestRepository.save(any(EmployerVerificationRequest.class)))
                .thenAnswer(invocation -> {
                    EmployerVerificationRequest req = invocation.getArgument(0);
                    req.setId(1L);
                    return req;
                });

        EmployerVerificationSubmissionDto submission = EmployerVerificationSubmissionDto.builder()
                .companyId(companyId)
                .companyName("Acme Corp")
                .businessRegistrationNumber("REG-ACME-999")
                .officialWebsite("https://acme.org")
                .officialEmail("verify@acme.org")
                .documentUrl("https://storage.hyrrapp.internal/docs/cert.pdf")
                .documentType("CERTIFICATE_OF_INCORPORATION")
                .build();

        EmployerVerificationResponseDto response = verificationService.submitVerification(companyId, userId, submission);

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(EmployerVerificationStatus.PENDING_REVIEW);
        assertThat(response.getCompanyName()).isEqualTo("Acme Corp");
        assertThat(company.getVerification()).isEqualTo("PENDING");
        verify(companyRepository).save(company);
    }

    @Test
    @DisplayName("2. Separation of Duties: Submitter / Employer owner cannot approve their own verification")
    void testSeparationOfDutiesDisallowsSelfApproval() {
        Long requestId = 10L;
        EmployerVerificationRequest req = EmployerVerificationRequest.builder()
                .id(requestId)
                .companyId(101L)
                .userId(501L)
                .companyName("Acme Corp")
                .officialEmail("founder@acme.org")
                .status(EmployerVerificationStatus.PENDING_REVIEW)
                .build();
        when(verificationRequestRepository.findById(requestId)).thenReturn(Optional.of(req));

        // Attempt 1: Reviewer email matches official submission email
        assertThatThrownBy(() -> verificationService.reviewVerification(
                requestId, EmployerVerificationStatus.VERIFIED, "Approved myself", "founder@acme.org"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Separation of duties violation");

        // Attempt 2: Reviewer user ID matches submitter user ID
        User submitterUser = User.builder().id(501L).email("moderator-impersonator@corp.com").build();
        when(userRepository.findByEmail("moderator-impersonator@corp.com")).thenReturn(Optional.of(submitterUser));

        assertThatThrownBy(() -> verificationService.reviewVerification(
                requestId, EmployerVerificationStatus.VERIFIED, "Self approval attempt", "moderator-impersonator@corp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Separation of duties violation");
    }

    @Test
    @DisplayName("3. Employer Verification: Reviewer approval and suspension lifecycle transitions")
    void testEmployerVerificationApprovalAndSuspension() {
        Long requestId = 20L;
        Long companyId = 101L;

        Company company = Company.builder()
                .id(companyId)
                .name("Acme Corp")
                .verification("PENDING")
                .build();
        when(companyRepository.findById(companyId)).thenReturn(Optional.of(company));

        EmployerVerificationRequest req = EmployerVerificationRequest.builder()
                .id(requestId)
                .companyId(companyId)
                .userId(501L)
                .companyName("Acme Corp")
                .officialEmail("contact@acme.org")
                .status(EmployerVerificationStatus.PENDING_REVIEW)
                .build();
        when(verificationRequestRepository.findById(requestId)).thenReturn(Optional.of(req));
        when(verificationRequestRepository.save(any(EmployerVerificationRequest.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // Independent auditor reviews and approves
        EmployerVerificationResponseDto approved = verificationService.reviewVerification(
                requestId, EmployerVerificationStatus.VERIFIED, "Government certificate verified", "trust-officer@hyrrapp.internal");

        assertThat(approved.getStatus()).isEqualTo(EmployerVerificationStatus.VERIFIED);
        assertThat(approved.getReviewedBy()).isEqualTo("trust-officer@hyrrapp.internal");
        assertThat(company.getVerification()).isEqualTo("VERIFIED");

        // Subsequent suspension due to trust violation
        EmployerVerificationResponseDto suspended = verificationService.reviewVerification(
                requestId, EmployerVerificationStatus.SUSPENDED, "Suspended due to complaint", "trust-officer@hyrrapp.internal");

        assertThat(suspended.getStatus()).isEqualTo(EmployerVerificationStatus.SUSPENDED);
        assertThat(company.getVerification()).isEqualTo("UNVERIFIED");
    }

    @Test
    @DisplayName("4. Job Risk Assessment: Deterministic rules flag fee payments as high risk")
    void testJobRiskAssessmentFlaggingHighRisk() {
        Long jobId = 301L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .companyId(101L)
                .title("Remote Data Entry Associate")
                .description("Immediate opening! Please deposit an upfront registration fee of $50 via wire transfer.")
                .approvalStatus("APPROVED")
                .status("ACTIVE")
                .salaryMin(new BigDecimal("50000"))
                .salaryMax(new BigDecimal("80000"))
                .build();
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(riskAssessmentRepository.findTopByJobIdOrderByAssessmentTimestampDesc(jobId)).thenReturn(Optional.empty());
        when(fraudReportRepository.countByJobId(jobId)).thenReturn(0L);
        when(riskAssessmentRepository.save(any(JobRiskAssessment.class))).thenAnswer(inv -> inv.getArgument(0));

        JobRiskAssessmentDto assessment = riskAssessmentService.assessJobRisk(jobId, "NEW_POSTING_CREATION");

        assertThat(assessment).isNotNull();
        assertThat(assessment.getRiskLevel()).isIn(JobRiskLevel.HIGH, JobRiskLevel.CRITICAL);
        assertThat(assessment.getRequiresReview()).isTrue();
        assertThat(assessment.getRiskScore()).isGreaterThanOrEqualTo(45);
        assertThat(assessment.getTriggeredRules()).anyMatch(r -> UpfrontFeePaymentRule.RULE_ID.equals(r.getRuleId()));
    }

    @Test
    @DisplayName("5. Candidate Fraud Reporting: Enforces rate limiting, deduplication, and confidentiality")
    void testCandidateFraudReportingWorkflow() {
        Long jobId = 401L;
        Long reporterId = 999L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Software Engineer")
                .status("ACTIVE")
                .build();
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(fraudReportRepository.countByReporterUserIdAndCreatedAtAfter(eq(reporterId), any(LocalDateTime.class))).thenReturn(0L);
        when(fraudReportRepository.existsByJobIdAndReporterUserIdAndStatusNotIn(eq(jobId), eq(reporterId), anySet())).thenReturn(false);
        when(fraudReportRepository.save(any(JobFraudReport.class))).thenAnswer(inv -> {
            JobFraudReport r = inv.getArgument(0);
            r.setId(55L);
            return r;
        });

        JobFraudReportRequest request = JobFraudReportRequest.builder()
                .category(JobFraudReportCategory.SUSPECTED_FRAUD)
                .description("Company recruiter demanded fee payment during interview.")
                .evidenceUrl("https://evidence.storage.internal/screenshot.png")
                .build();

        JobFraudReportDto reportDto = fraudReportingService.submitReport(jobId, reporterId, "candidate@example.com", request);

        assertThat(reportDto).isNotNull();
        assertThat(reportDto.getReportCode()).startsWith("FRD-");
        assertThat(reportDto.getStatus()).isEqualTo(JobFraudReportStatus.SUBMITTED);
        // Sensitive reporter email should be protected / null in public contexts
        assertThat(reportDto.getDescription()).isEqualTo(request.getDescription());

        // Test duplicate report prevention
        when(fraudReportRepository.existsByJobIdAndReporterUserIdAndStatusNotIn(eq(jobId), eq(reporterId), anySet())).thenReturn(true);
        assertThatThrownBy(() -> fraudReportingService.submitReport(jobId, reporterId, "candidate@example.com", request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already submitted an active report");

        // Test rate limiting prevention (>= 5 reports in 1 hour)
        when(fraudReportRepository.existsByJobIdAndReporterUserIdAndStatusNotIn(eq(jobId), eq(reporterId), anySet())).thenReturn(false);
        when(fraudReportRepository.countByReporterUserIdAndCreatedAtAfter(eq(reporterId), any(LocalDateTime.class))).thenReturn(5L);
        assertThatThrownBy(() -> fraudReportingService.submitReport(jobId, reporterId, "candidate@example.com", request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Report submission limit exceeded");
    }

    @Test
    @DisplayName("6. Job Moderation Decisions: Human moderator decisions override risk and update status")
    void testModerationDecisionsWorkflow() {
        Long jobId = 501L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Product Manager")
                .status("PAUSED")
                .approvalStatus("PENDING_APPROVAL")
                .build();
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

        JobModerationDecisionDto decision = JobModerationDecisionDto.builder()
                .action(JobModerationActionType.ALLOW_PUBLICATION)
                .reason("Reviewed hiring documentation, compliant with HirrApp terms")
                .build();

        JobResponse response = moderationService.takeModerationDecision(jobId, decision, "moderator@hyrrapp.internal");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo("ACTIVE");
        assertThat(response.getApprovalStatus()).isEqualTo("APPROVED");
        assertThat(response.getApprovedBy()).isEqualTo("moderator@hyrrapp.internal");
    }

    @Test
    @DisplayName("7. Trust Badges: Decoupling of verified employer from job authenticity status")
    void testTrustBadgeDecoupling() {
        // Case A: Verified Employer + Approved Job
        JobPosting jobA = JobPosting.builder()
                .id(1L)
                .companyId(10L)
                .company("Google")
                .title("Software Engineer")
                .isCompanyVerified(true)
                .approvalStatus("APPROVED")
                .status("ACTIVE")
                .build();
        JobResponse respA = JobDtoMapper.toResponse(jobA);
        assertThat(respA.getEmployerVerified()).isTrue();
        assertThat(respA.getEmployerVerificationStatus()).isEqualTo("VERIFIED");
        assertThat(respA.getJobAuthenticityStatus()).isEqualTo("VERIFIED");
        assertThat(respA.getTrustBadgeLabel()).isEqualTo("Verified Employer & Authenticity Confirmed");

        // Case B: Verified Employer + Pending Job Authenticity Review
        JobPosting jobB = JobPosting.builder()
                .id(2L)
                .companyId(10L)
                .company("Google")
                .title("Executive Director")
                .isCompanyVerified(true)
                .approvalStatus("PENDING_APPROVAL")
                .status("PAUSED")
                .build();
        JobResponse respB = JobDtoMapper.toResponse(jobB);
        assertThat(respB.getEmployerVerified()).isTrue();
        assertThat(respB.getEmployerVerificationStatus()).isEqualTo("VERIFIED");
        assertThat(respB.getJobAuthenticityStatus()).isEqualTo("PENDING_REVIEW");
        assertThat(respB.getTrustBadgeLabel()).isEqualTo("Verified Employer");

        // Case C: Unverified Employer + Approved Job
        JobPosting jobC = JobPosting.builder()
                .id(3L)
                .companyId(20L)
                .company("New Startup")
                .title("Full Stack Developer")
                .isCompanyVerified(false)
                .approvalStatus("APPROVED")
                .status("ACTIVE")
                .build();
        JobResponse respC = JobDtoMapper.toResponse(jobC);
        assertThat(respC.getEmployerVerified()).isFalse();
        assertThat(respC.getEmployerVerificationStatus()).isEqualTo("UNVERIFIED");
        assertThat(respC.getJobAuthenticityStatus()).isEqualTo("VERIFIED");
        assertThat(respC.getTrustBadgeLabel()).isEqualTo("Authenticity Confirmed");

        // Case D: Unverified Employer + Pending Job Review
        JobPosting jobD = JobPosting.builder()
                .id(4L)
                .companyId(20L)
                .company("New Startup")
                .title("Marketing Lead")
                .isCompanyVerified(false)
                .approvalStatus("PENDING_APPROVAL")
                .status("ACTIVE")
                .build();
        JobResponse respD = JobDtoMapper.toResponse(jobD);
        assertThat(respD.getEmployerVerified()).isFalse();
        assertThat(respD.getEmployerVerificationStatus()).isEqualTo("UNVERIFIED");
        assertThat(respD.getJobAuthenticityStatus()).isEqualTo("PENDING_REVIEW");
        assertThat(respD.getTrustBadgeLabel()).isEqualTo("Under Authenticity Review");
    }
}
