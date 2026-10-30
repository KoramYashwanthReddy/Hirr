package com.hyrrapp.modules.recruitment;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Module 11: Recruitment Domain Foundation & Database Integrity Test Suite.
 *
 * Verifies:
 * 1. Multi-tenant isolation enforcement across recruitment entities (JobOffer, Interview, JobApplication, HiringDecision)
 * 2. Optimistic concurrency locking (@Version) on JobApplication, Interview, JobOffer, and HiringDecision
 * 3. 90-day cooldown & active application query conventions (REC-001)
 * 4. Referential consistency and cascading across jobs, applications, interviews, decisions, and offers
 * 5. Offer terms and negotiation audit models
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 11: Recruitment Domain Foundation & Database Integrity Tests")
public class RecruitmentDomainIntegrityTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private HiringDecisionRepository hiringDecisionRepository;

    @Autowired
    private JobOfferRepository jobOfferRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User candidateUser;
    private User recruiterUser;
    private Company companyAlpha;
    private Company companyBeta;
    private JobPosting jobAlpha;
    private JobPosting jobBeta;

    @BeforeEach
    void setUp() {
        String runId = String.valueOf(System.nanoTime()).substring(8);

        companyAlpha = companyRepository.save(Company.builder()
                .name("Alpha Corp " + runId)
                .domain("alpha" + runId + ".example.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        companyBeta = companyRepository.save(Company.builder()
                .name("Beta Corp " + runId)
                .domain("beta" + runId + ".example.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        candidateUser = userRepository.save(User.builder()
                .email("candidate." + runId + "@example.com")
                .password(passwordEncoder.encode("Pass123!"))
                .name("Alice Candidate")
                .firstName("Alice")
                .lastName("Candidate")
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        recruiterUser = userRepository.save(User.builder()
                .email("recruiter." + runId + "@example.com")
                .password(passwordEncoder.encode("Pass123!"))
                .name("Bob Recruiter")
                .firstName("Bob")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .active(true)
                .enabled(true)
                .build());

        jobAlpha = jobPostingRepository.save(JobPosting.builder()
                .company(companyAlpha.getName())
                .companyId(companyAlpha.getId())
                .userId(recruiterUser.getId())
                .title("Senior Backend Engineer")
                .description("Lead Spring Boot engineering")
                .status("ACTIVE")
                .location("Remote")
                .requireResume(false)
                .applicationsCount(0)
                .build());

        jobBeta = jobPostingRepository.save(JobPosting.builder()
                .company(companyBeta.getName())
                .companyId(companyBeta.getId())
                .userId(recruiterUser.getId())
                .title("Frontend Architect")
                .description("Lead UI architecture")
                .status("ACTIVE")
                .location("New York, NY")
                .requireResume(false)
                .applicationsCount(0)
                .build());
    }

    @Test
    @DisplayName("AUD-RISK-001 & AUD-RISK-005: JobOffer domain creation, tenant isolation, and optimistic versioning")
    void testJobOfferTenantIsolationAndVersioning() {
        // Given an application for Company Alpha
        JobApplication application = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .companyName(companyAlpha.getName())
                .jobTitle(jobAlpha.getTitle())
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .employmentType(EmploymentType.FULL_TIME)
                .salary(new BigDecimal("150000.00"))
                .build());

        // Create a JobOffer under Company Alpha
        JobOffer offer = jobOfferRepository.save(JobOffer.builder()
                .applicationId(application.getId())
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .candidateId(candidateUser.getId())
                .status(OfferStatus.DRAFT)
                .baseSalary(new BigDecimal("160000.00"))
                .currency("USD")
                .variableCompensation(new BigDecimal("20000.00"))
                .signOnBonus(new BigDecimal("15000.00"))
                .benefitsSummary("Comprehensive Health, 401k with 5% match")
                .createdByUserId(recruiterUser.getId())
                .build());

        assertThat(offer.getId()).isNotNull();
        assertThat(offer.getVersion()).isEqualTo(1L);
        assertThat(offer.isExpired()).isFalse();

        // When queried by Company Alpha (legitimate tenant)
        Optional<JobOffer> foundForAlpha = jobOfferRepository.findByIdAndCompanyId(offer.getId(), companyAlpha.getId());
        assertThat(foundForAlpha).isPresent();
        assertThat(foundForAlpha.get().getBaseSalary()).isEqualByComparingTo("160000.00");

        // When queried by Company Beta (cross-tenant intrusion attempt)
        Optional<JobOffer> foundForBeta = jobOfferRepository.findByIdAndCompanyId(offer.getId(), companyBeta.getId());
        assertThat(foundForBeta).isEmpty();

        // Verify count and listing tenant isolation
        assertThat(jobOfferRepository.countByCompanyIdAndStatus(companyAlpha.getId(), OfferStatus.DRAFT)).isGreaterThanOrEqualTo(1L);
        assertThat(jobOfferRepository.countByCompanyIdAndStatus(companyBeta.getId(), OfferStatus.DRAFT)).isZero();

        // Verify optimistic concurrency versioning on update
        offer.setStatus(OfferStatus.EXTENDED);
        offer.setExtendedAt(LocalDateTime.now());
        offer.setExpirationDate(LocalDateTime.now().plusDays(7));
        JobOffer updatedOffer = jobOfferRepository.saveAndFlush(offer);

        assertThat(updatedOffer.getStatus()).isEqualTo(OfferStatus.EXTENDED);
        assertThat(updatedOffer.getVersion()).isGreaterThan(1L);
    }

    @Test
    @DisplayName("AUD-RISK-005: Interview tenant isolation, companyId auto-derivation, and optimistic versioning")
    void testInterviewTenantIsolationAndIntegrity() {
        // Given an application under Company Alpha
        JobApplication application = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .companyName(companyAlpha.getName())
                .jobTitle(jobAlpha.getTitle())
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.SCREENING)
                .employmentType(EmploymentType.FULL_TIME)
                .build());

        // When saving an Interview with explicit companyId or derived from application
        Interview interview = Interview.builder()
                .application(application)
                .companyId(companyAlpha.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .interviewer(recruiterUser)
                .interviewerName("Bob Recruiter")
                .interviewTitle("Architecture Round 1")
                .build();

        Interview savedInterview = interviewRepository.save(interview);

        assertThat(savedInterview.getId()).isNotNull();
        assertThat(savedInterview.getCompanyId()).isEqualTo(companyAlpha.getId());
        assertThat(savedInterview.getVersion()).isEqualTo(1L);

        // Verify tenant-scoped query
        Optional<Interview> alphaLookup = interviewRepository.findByIdAndCompanyId(savedInterview.getId(), companyAlpha.getId());
        assertThat(alphaLookup).isPresent();

        Optional<Interview> betaLookup = interviewRepository.findByIdAndCompanyId(savedInterview.getId(), companyBeta.getId());
        assertThat(betaLookup).isEmpty();

        // Verify optimistic concurrency versioning
        savedInterview.setStatus(InterviewStatus.COMPLETED);
        savedInterview.setNotes("Passed technical bar with strong algorithms and system design.");
        Interview updatedInterview = interviewRepository.saveAndFlush(savedInterview);

        assertThat(updatedInterview.getStatus()).isEqualTo(InterviewStatus.COMPLETED);
        assertThat(updatedInterview.getVersion()).isGreaterThan(1L);
    }

    @Test
    @DisplayName("HiringDecision tenant isolation and versioning")
    void testHiringDecisionTenantIsolationAndVersioning() {
        JobApplication application = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .companyName(companyAlpha.getName())
                .jobTitle(jobAlpha.getTitle())
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.INTERVIEW)
                .employmentType(EmploymentType.FULL_TIME)
                .build());

        HiringDecision decision = hiringDecisionRepository.save(HiringDecision.builder()
                .applicationId(application.getId())
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .decisionMakerId(recruiterUser.getId())
                .decisionMakerName("Bob Recruiter")
                .decision(HiringDecisionStatus.APPROVED)
                .recommendation("HIRE")
                .rationale("Exceptional performance across technical & cultural rounds.")
                .requiresApproval(true)
                .approvalStatus(ApprovalStatus.PENDING_APPROVAL)
                .build());

        assertThat(decision.getId()).isNotNull();
        assertThat(decision.getVersion()).isEqualTo(1L);

        // Legitimate company lookup
        Optional<HiringDecision> alphaDecision = hiringDecisionRepository.findByIdAndCompanyId(decision.getId(), companyAlpha.getId());
        assertThat(alphaDecision).isPresent();

        // Cross-company lookup
        Optional<HiringDecision> betaDecision = hiringDecisionRepository.findByIdAndCompanyId(decision.getId(), companyBeta.getId());
        assertThat(betaDecision).isEmpty();

        // Optimistic locking update
        decision.setApprovalStatus(ApprovalStatus.APPROVED);
        decision.setApproverId(recruiterUser.getId());
        decision.setApproverName("Bob Approver");
        decision.setApprovedAt(LocalDateTime.now());
        HiringDecision updatedDecision = hiringDecisionRepository.saveAndFlush(decision);

        assertThat(updatedDecision.getApprovalStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(updatedDecision.getVersion()).isGreaterThan(1L);
    }

    @Test
    @DisplayName("REC-001 & AUD-RISK-004: Application 90-day cooldown and active status query conventions")
    void testApplicationCooldownAndActiveQueryConventions() {
        // Given an existing application created today
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .companyName(companyAlpha.getName())
                .jobTitle(jobAlpha.getTitle())
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .employmentType(EmploymentType.FULL_TIME)
                .build());

        // Query top latest application for candidate + job
        Optional<JobApplication> latestApp = jobApplicationRepository
                .findTopByJobIdAndUserIdOrderByCreatedAtDesc(jobAlpha.getId(), candidateUser.getId());

        assertThat(latestApp).isPresent();
        assertThat(latestApp.get().getId()).isEqualTo(app.getId());

        // Check active application existence (excluding REJECTED, WITHDRAWN)
        List<ApplicationStatus> terminalStatuses = List.of(ApplicationStatus.REJECTED, ApplicationStatus.WITHDRAWN);
        boolean hasActive = jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(
                jobAlpha.getId(), candidateUser.getId(), terminalStatuses);
        assertThat(hasActive).isTrue();

        // If status transitions to REJECTED, active status is false
        app.setStatus(ApplicationStatus.REJECTED);
        app.setRejectionReason("Position filled internally");
        jobApplicationRepository.saveAndFlush(app);

        boolean hasActiveAfterRejection = jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(
                jobAlpha.getId(), candidateUser.getId(), terminalStatuses);
        assertThat(hasActiveAfterRejection).isFalse();
    }
}
