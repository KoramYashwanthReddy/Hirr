package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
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
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 29: Job Authenticity, Risk Assessment, Fraud Reporting & Compliance Integration Tests")
class Module29JobAuthenticityAndFraudReportingIntegrationTest {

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

    private ObjectMapper objectMapper;
    private List<JobRiskRule> riskRules;

    private EmployerVerificationService verificationService;
    private JobRiskAssessmentService riskAssessmentService;
    private JobFraudReportingService fraudReportingService;
    private JobModerationService moderationService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        // Instantiate concrete rule components
        riskRules = List.of(
                new UnverifiedEmployerRule(),
                new UpfrontFeePaymentRule(),
                new SuspiciousContactBypassRule(),
                new CompensationAnomalyRule(),
                new SensitiveCandidateDataRule(),
                new DuplicatePostingSpamRule(),
                new DiscriminatoryContentRule()
        );

        verificationService = new EmployerVerificationServiceImpl(
                verificationRequestRepository,
                companyRepository,
                Optional.empty(),
                Optional.of(notificationService),
                Optional.of(auditLogService)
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

    // =========================================================================
    // 1. DETERMINISTIC RISK RULES UNIT EVALUATION
    // =========================================================================

    @Test
    @DisplayName("UpfrontFeePaymentRule: triggers CRITICAL risk and requiresReview on prohibited payment keywords")
    void testUpfrontFeePaymentRuleTriggers() {
        JobPosting suspiciousJob = JobPosting.builder()
                .id(1L)
                .title("Data Entry Clerk")
                .description("Immediate joining. An initial training fee of $150 is required before receiving starter kit.")
                .build();

        JobRiskRuleContext context = JobRiskRuleContext.builder()
                .job(suspiciousJob)
                .employerVerified(true)
                .build();

        JobRiskRule rule = new UpfrontFeePaymentRule();
        JobRiskRuleResult result = rule.evaluate(context);

        assertThat(result.isTriggered()).isTrue();
        assertThat(result.getRuleId()).isEqualTo("R-PAY-UPFRONT-FEE");
        assertThat(result.getSeverity()).isEqualTo("CRITICAL");
        assertThat(result.getPoints()).isEqualTo(50);
        assertThat(result.isRequiresReview()).isTrue();
        assertThat(result.getEvidenceSnippet()).contains("training fee");
    }

    @Test
    @DisplayName("SensitiveCandidateDataRule: triggers CRITICAL risk on pre-hire banking/credential requests")
    void testSensitiveCandidateDataRuleTriggers() {
        JobPosting suspiciousJob = JobPosting.builder()
                .id(2L)
                .title("Customer Support Representative")
                .description("Please email your bank account number and photo of debit card for background verification.")
                .build();

        JobRiskRuleContext context = JobRiskRuleContext.builder()
                .job(suspiciousJob)
                .employerVerified(true)
                .build();

        JobRiskRule rule = new SensitiveCandidateDataRule();
        JobRiskRuleResult result = rule.evaluate(context);

        assertThat(result.isTriggered()).isTrue();
        assertThat(result.getRuleId()).isEqualTo("R-SENS-DATA");
        assertThat(result.getSeverity()).isEqualTo("CRITICAL");
        assertThat(result.getPoints()).isEqualTo(50);
        assertThat(result.isRequiresReview()).isTrue();
    }

    @Test
    @DisplayName("CompensationAnomalyRule: triggers on negative or reversed min>max salary")
    void testCompensationAnomalyRule() {
        JobPosting reversedJob = JobPosting.builder()
                .id(3L)
                .title("Software Engineer")
                .salaryMin(new BigDecimal("120000.00"))
                .salaryMax(new BigDecimal("80000.00"))
                .build();

        JobRiskRuleContext context = JobRiskRuleContext.builder()
                .job(reversedJob)
                .employerVerified(true)
                .build();

        JobRiskRule rule = new CompensationAnomalyRule();
        JobRiskRuleResult result = rule.evaluate(context);

        assertThat(result.isTriggered()).isTrue();
        assertThat(result.getRuleId()).isEqualTo("R-COMP-ANOMALY");
        assertThat(result.getPoints()).isEqualTo(20);
        assertThat(result.getReason()).contains("strictly greater than");
    }

    @Test
    @DisplayName("SuspiciousContactBypassRule: triggers on external messaging bypass and corporate free webmail")
    void testSuspiciousContactBypassRule() {
        JobPosting bypassJob = JobPosting.builder()
                .id(4L)
                .title("Graphic Designer")
                .description("Do not apply through the website, send message on WhatsApp directly.")
                .contactEmail("hr.acme@gmail.com")
                .companyId(10L)
                .build();

        JobRiskRuleContext context = JobRiskRuleContext.builder()
                .job(bypassJob)
                .employerVerified(true)
                .build();

        JobRiskRule rule = new SuspiciousContactBypassRule();
        JobRiskRuleResult result = rule.evaluate(context);

        assertThat(result.isTriggered()).isTrue();
        assertThat(result.getRuleId()).isEqualTo("R-CONT-BYPASS");
        assertThat(result.getPoints()).isEqualTo(30);
    }

    @Test
    @DisplayName("DiscriminatoryContentRule: triggers on explicit discriminatory terms")
    void testDiscriminatoryContentRule() {
        JobPosting nonInclusiveJob = JobPosting.builder()
                .id(5L)
                .title("Front Desk Executive")
                .description("Looking for young energetic female candidates only for front desk.")
                .build();

        JobRiskRuleContext context = JobRiskRuleContext.builder()
                .job(nonInclusiveJob)
                .employerVerified(true)
                .build();

        JobRiskRule rule = new DiscriminatoryContentRule();
        JobRiskRuleResult result = rule.evaluate(context);

        assertThat(result.isTriggered()).isTrue();
        assertThat(result.getRuleId()).isEqualTo("R-DISC-LANG");
        assertThat(result.getSeverity()).isEqualTo("HIGH");
        assertThat(result.getPoints()).isEqualTo(35);
    }

    // =========================================================================
    // 2. END-TO-END RISK ASSESSMENT SERVICE & HUMAN OVERRIDE
    // =========================================================================

    @Test
    @DisplayName("JobRiskAssessmentService: calculates aggregate score, assigns CRITICAL level and flags for review")
    void testRiskAssessmentAggregatesPoints() {
        JobPosting scamJob = JobPosting.builder()
                .id(101L)
                .title("Remote Data Analyst")
                .company("Acme Global")
                .description("Send training fee of $100 via telegram to start. Female only.")
                .salaryMin(new BigDecimal("90000"))
                .salaryMax(new BigDecimal("70000"))
                .build();

        when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(scamJob));
        when(riskAssessmentRepository.findTopByJobIdOrderByAssessmentTimestampDesc(101L)).thenReturn(Optional.empty());
        when(riskAssessmentRepository.save(any(JobRiskAssessment.class))).thenAnswer(invocation -> {
            JobRiskAssessment a = invocation.getArgument(0);
            a.setId(501L);
            return a;
        });

        JobRiskAssessmentDto assessment = riskAssessmentService.assessJobRisk(101L, "TEST_TRIGGER");

        assertThat(assessment).isNotNull();
        assertThat(assessment.getRiskLevel()).isEqualTo(JobRiskLevel.CRITICAL);
        assertThat(assessment.getRiskScore()).isGreaterThanOrEqualTo(75);
        assertThat(assessment.getRequiresReview()).isTrue();
        assertThat(assessment.getStatus()).isEqualTo(JobRiskAssessmentStatus.UNDER_REVIEW);
        assertThat(assessment.getTriggeredRules()).isNotEmpty();

        // Verify publication eligibility is rejected
        when(riskAssessmentRepository.findTopByJobIdOrderByAssessmentTimestampDesc(101L))
                .thenReturn(Optional.of(JobRiskAssessment.builder()
                        .riskLevel(JobRiskLevel.CRITICAL)
                        .requiresReview(true)
                        .isOverridden(false)
                        .build()));

        boolean eligible = riskAssessmentService.isEligibleForPublication(101L);
        assertThat(eligible).isFalse();
    }

    @Test
    @DisplayName("JobRiskAssessmentService: human override clears review requirement and is preserved against stale automation")
    void testHumanOverridePreserved() {
        JobRiskAssessment existingAssessment = JobRiskAssessment.builder()
                .id(200L)
                .jobId(102L)
                .riskLevel(JobRiskLevel.HIGH)
                .riskScore(65)
                .requiresReview(true)
                .status(JobRiskAssessmentStatus.UNDER_REVIEW)
                .isOverridden(false)
                .build();

        JobPosting job = JobPosting.builder().id(102L).title("Senior Architect").company("Tech Corp").build();
        when(riskAssessmentRepository.findById(200L)).thenReturn(Optional.of(existingAssessment));
        when(jobPostingRepository.findById(102L)).thenReturn(Optional.of(job));
        when(riskAssessmentRepository.save(any(JobRiskAssessment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        JobRiskAssessmentDto overridden = riskAssessmentService.overrideAssessment(
                200L,
                JobRiskOverrideRequest.builder().reason("Verified with HR director via phone").build(),
                "moderator@hyrrapp.com"
        );

        assertThat(overridden.getIsOverridden()).isTrue();
        assertThat(overridden.getOverriddenBy()).isEqualTo("moderator@hyrrapp.com");
        assertThat(overridden.getStatus()).isEqualTo(JobRiskAssessmentStatus.OVERRIDDEN);
        assertThat(overridden.getRequiresReview()).isFalse();

        // Verify automated reassessment preserves human override
        when(riskAssessmentRepository.findTopByJobIdOrderByAssessmentTimestampDesc(102L))
                .thenReturn(Optional.of(existingAssessment));

        JobRiskAssessmentDto reassessed = riskAssessmentService.assessJobRisk(102L, "RE_EVALUATION");
        assertThat(reassessed.getIsOverridden()).isTrue();
    }

    // =========================================================================
    // 3. FRAUD REPORTING, RATE LIMITING & DEDUPLICATION
    // =========================================================================

    @Test
    @DisplayName("JobFraudReportingService: submits report, generates code, and prevents duplicate report spam")
    void testFraudReportSubmissionAndDeduplication() {
        JobPosting targetJob = JobPosting.builder().id(301L).title("Customer Specialist").company("Globex").build();
        when(jobPostingRepository.findById(301L)).thenReturn(Optional.of(targetJob));
        when(fraudReportRepository.countByReporterUserIdAndCreatedAtAfter(eq(99L), any(LocalDateTime.class))).thenReturn(0L);
        when(fraudReportRepository.existsByJobIdAndReporterUserIdAndStatusNotIn(eq(301L), eq(99L), anyCollection())).thenReturn(false);

        when(fraudReportRepository.save(any(JobFraudReport.class))).thenAnswer(invocation -> {
            JobFraudReport r = invocation.getArgument(0);
            r.setId(777L);
            return r;
        });

        JobFraudReportDto report = fraudReportingService.submitReport(
                301L, 99L, "seeker@example.com",
                JobFraudReportRequest.builder()
                        .category(JobFraudReportCategory.FEE_OR_PAYMENT_REQUEST)
                        .description("Employer asked for $200 processing fee before interview scheduling.")
                        .build()
        );

        assertThat(report).isNotNull();
        assertThat(report.getId()).isEqualTo(777L);
        assertThat(report.getReportCode()).startsWith("FRD-");
        assertThat(report.getCategory()).isEqualTo(JobFraudReportCategory.FEE_OR_PAYMENT_REQUEST);
        assertThat(report.getStatus()).isEqualTo(JobFraudReportStatus.SUBMITTED);

        // Deduplication test: second submission from same user for same job throws BadRequestException
        when(fraudReportRepository.existsByJobIdAndReporterUserIdAndStatusNotIn(eq(301L), eq(99L), anyCollection())).thenReturn(true);

        assertThatThrownBy(() -> fraudReportingService.submitReport(
                301L, 99L, "seeker@example.com",
                JobFraudReportRequest.builder()
                        .category(JobFraudReportCategory.FEE_OR_PAYMENT_REQUEST)
                        .description("Second attempt to report same job.")
                        .build()
        )).isInstanceOf(BadRequestException.class)
          .hasMessageContaining("already submitted an active report");
    }

    @Test
    @DisplayName("JobFraudReportingService: enforces rate limit of maximum 5 reports per hour")
    void testFraudReportRateLimitExceeded() {
        JobPosting targetJob = JobPosting.builder().id(302L).title("Marketing Associate").build();
        when(jobPostingRepository.findById(302L)).thenReturn(Optional.of(targetJob));
        when(fraudReportRepository.countByReporterUserIdAndCreatedAtAfter(eq(99L), any(LocalDateTime.class))).thenReturn(5L);

        assertThatThrownBy(() -> fraudReportingService.submitReport(
                302L, 99L, "seeker@example.com",
                JobFraudReportRequest.builder()
                        .category(JobFraudReportCategory.SUSPECTED_FRAUD)
                        .description("This listing seems suspicious and asks for deposits.")
                        .build()
        )).isInstanceOf(BadRequestException.class)
          .hasMessageContaining("limit exceeded");
    }

    // =========================================================================
    // 4. EMPLOYER VERIFICATION WORKFLOW & SAFE EVIDENCE
    // =========================================================================

    @Test
    @DisplayName("EmployerVerificationService: submits verification and rejects unsafe executable document formats")
    void testEmployerVerificationSubmission() {
        // Unsafe document rejection test
        assertThatThrownBy(() -> verificationService.submitVerification(
                10L, 50L,
                EmployerVerificationSubmissionDto.builder()
                        .companyName("Acme Corp")
                        .businessRegistrationNumber("REG-123456")
                        .officialEmail("contact@acmecorp.com")
                        .documentUrl("https://storage.hyrrapp.com/evidence/setup.exe")
                        .documentType("CERTIFICATE")
                        .build()
        )).isInstanceOf(BadRequestException.class)
          .hasMessageContaining("Unsupported or unsafe document file format");

        // Valid submission test
        Company company = Company.builder().id(10L).name("Acme Corp").verification("UNVERIFIED").build();
        when(companyRepository.findById(10L)).thenReturn(Optional.of(company));
        when(verificationRequestRepository.save(any(EmployerVerificationRequest.class))).thenAnswer(invocation -> {
            EmployerVerificationRequest req = invocation.getArgument(0);
            req.setId(901L);
            return req;
        });

        EmployerVerificationResponseDto response = verificationService.submitVerification(
                10L, 50L,
                EmployerVerificationSubmissionDto.builder()
                        .companyName("Acme Corp")
                        .businessRegistrationNumber("REG-123456")
                        .officialEmail("contact@acmecorp.com")
                        .documentUrl("https://storage.hyrrapp.com/evidence/certificate_of_inc.pdf")
                        .documentType("CERTIFICATE_OF_INCORPORATION")
                        .build()
        );

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(901L);
        assertThat(response.getStatus()).isEqualTo(EmployerVerificationStatus.PENDING_REVIEW);
        assertThat(company.getVerification()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("EmployerVerificationService: admin approval marks company verified and dispatches notification")
    void testEmployerVerificationApproval() {
        EmployerVerificationRequest req = EmployerVerificationRequest.builder()
                .id(901L)
                .companyId(10L)
                .userId(50L)
                .companyName("Acme Corp")
                .status(EmployerVerificationStatus.PENDING_REVIEW)
                .build();

        Company company = Company.builder().id(10L).name("Acme Corp").verification("PENDING").build();
        when(verificationRequestRepository.findById(901L)).thenReturn(Optional.of(req));
        when(verificationRequestRepository.save(any(EmployerVerificationRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(companyRepository.findById(10L)).thenReturn(Optional.of(company));

        EmployerVerificationResponseDto approved = verificationService.reviewVerification(
                901L, EmployerVerificationStatus.VERIFIED, "Official tax and incorporation records verified", "admin@hyrrapp.com"
        );

        assertThat(approved.getStatus()).isEqualTo(EmployerVerificationStatus.VERIFIED);
        assertThat(company.getVerification()).isEqualTo("VERIFIED");
        verify(notificationService, times(1)).createNotification(any());
    }

    // =========================================================================
    // 5. MODERATION WORKFLOW ACTIONS ON JOB LIFECYCLE
    // =========================================================================

    @Test
    @DisplayName("JobModerationService: pauses, rejects, and restores job listings with audit and notification records")
    void testJobModerationLifecycleActions() {
        JobPosting job = JobPosting.builder()
                .id(888L)
                .title("Operations Coordinator")
                .company("Zephyr Logistics")
                .userId(70L)
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .build();

        when(jobPostingRepository.findById(888L)).thenReturn(Optional.of(job));
        when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // 1. Pause action
        JobResponse paused = moderationService.takeModerationDecision(
                888L,
                JobModerationDecisionDto.builder()
                        .action(JobModerationActionType.PAUSE_LISTING)
                        .reason("Pending investigation on suspicious compensation claims")
                        .build(),
                "moderator@hyrrapp.com"
        );

        assertThat(job.getStatus()).isEqualTo("PAUSED");
        assertThat(job.getApprovalNotes()).contains("Listing paused by moderation");

        // 2. Restore action
        JobResponse restored = moderationService.takeModerationDecision(
                888L,
                JobModerationDecisionDto.builder()
                        .action(JobModerationActionType.RESTORE_LISTING)
                        .reason("Employer submitted verifiable documentation")
                        .build(),
                "moderator@hyrrapp.com"
        );

        assertThat(job.getStatus()).isEqualTo("ACTIVE");
        assertThat(job.getApprovalStatus()).isEqualTo("APPROVED");
        verify(notificationService, atLeastOnce()).createNotification(any());
    }
}
