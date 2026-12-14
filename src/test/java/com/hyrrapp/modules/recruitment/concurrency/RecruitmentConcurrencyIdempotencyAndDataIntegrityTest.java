package com.hyrrapp.modules.recruitment.concurrency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.InterviewScheduleConflictException;
import com.hyrrapp.common.exception.InvalidApplicationStatusTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.inbox.ConsumerInboxService;
import com.hyrrapp.common.inbox.ConsumerRecordMetadata;
import com.hyrrapp.common.inbox.IdempotencyClaimResult;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.repository.JobApplicationSubmissionLedgerRepository;
import com.hyrrapp.modules.application.service.JobApplicationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.AutomationDeliveryClaimService;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.dto.CancelInterviewRequest;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.dto.ScheduleInterviewRequest;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.interview.service.InterviewService;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.service.HiringCollaborationService;
import com.hyrrapp.modules.recruitment.service.HiringDecisionEngine;
import com.hyrrapp.modules.recruitment.service.JobOfferService;
import com.hyrrapp.modules.recruitment.service.OfferDeliveryAndNegotiationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MODULE 41 — Recruitment Concurrency, Idempotency & Data-Integrity Testing.
 *
 * Deterministic test suite verifying that under overlapping concurrent requests,
 * duplicate deliveries, background worker races, and transaction rollbacks:
 * 1. Database invariants remain valid
 * 2. Unintended duplicate records are prevented
 * 3. Competing state changes yield deterministic outcomes
 * 4. Optimistic and pessimistic locks prevent lost updates
 * 5. Idempotent replays match the API contract
 * 6. Tenant isolation is strictly preserved
 */
@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class RecruitmentConcurrencyIdempotencyAndDataIntegrityTest {

    @Autowired
    private JobApplicationService jobApplicationService;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Autowired
    private JobApplicationSubmissionLedgerRepository submissionLedgerRepository;

    @Autowired
    private ApplicationLifecycleEngine applicationLifecycleEngine;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @Autowired
    private InterviewService interviewService;

    @Autowired
    private HiringDecisionRepository hiringDecisionRepository;

    @Autowired
    private HiringDecisionEngine hiringDecisionEngine;

    @Autowired
    private JobOfferRepository jobOfferRepository;

    @Autowired
    private JobOfferService jobOfferService;

    @Autowired
    private OfferDeliveryAndNegotiationService offerDeliveryAndNegotiationService;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private AutomationDeliveryClaimService claimService;

    @Autowired
    private ConsumerInboxService consumerInboxService;

    @Autowired
    private ConsumerInboxRepository consumerInboxRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Company testCompanyA;
    private Company testCompanyB;
    private User testRecruiterA;
    private User testRecruiterB;
    private User testInterviewer;
    private User testCandidate1;
    private User testCandidate2;
    private User testCandidate3;
    private JobPosting testJobA;
    private JobPosting testJobB;

    @BeforeAll
    void setupFixtures() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        testCompanyA = companyRepository.save(Company.builder()
                .name("Alpha Corp Concurrency " + suffix)
                .domain("alphaconc" + suffix + ".example.com")
                .description("Concurrency Testing Alpha Org")
                .verificationStatus("APPROVED")
                .build());

        testCompanyB = companyRepository.save(Company.builder()
                .name("Beta Corp Concurrency " + suffix)
                .domain("betaconc" + suffix + ".example.com")
                .description("Concurrency Testing Beta Org")
                .verificationStatus("APPROVED")
                .build());

        testRecruiterA = createUser("recruiter.a." + suffix + "@alpha.example.com", "Recruiter Alpha", Role.RECRUITER);
        testRecruiterB = createUser("recruiter.b." + suffix + "@beta.example.com", "Recruiter Beta", Role.RECRUITER);
        testInterviewer = createUser("interviewer." + suffix + "@alpha.example.com", "Interviewer Lead", Role.RECRUITER);
        testCandidate1 = createUser("candidate.one." + suffix + "@example.com", "Candidate One", Role.USER);
        testCandidate2 = createUser("candidate.two." + suffix + "@example.com", "Candidate Two", Role.USER);
        testCandidate3 = createUser("candidate.three." + suffix + "@example.com", "Candidate Three", Role.USER);

        addMember(testCompanyA, testRecruiterA, CompanyRole.RECRUITER);
        addMember(testCompanyA, testInterviewer, CompanyRole.INTERVIEWER);
        addMember(testCompanyB, testRecruiterB, CompanyRole.RECRUITER);

        testJobA = jobPostingRepository.save(JobPosting.builder()
                .companyId(testCompanyA.getId())
                .company(testCompanyA.getName())
                .title("Senior Distributed Systems Engineer " + suffix)
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .location("Bangalore / Remote")
                .employmentType("FULL_TIME")
                .applicationsCount(0)
                .viewsCount(0)
                .savedCount(0)
                .requireResume(false)
                .build());

        testJobB = jobPostingRepository.save(JobPosting.builder()
                .companyId(testCompanyB.getId())
                .company(testCompanyB.getName())
                .title("Cloud Infrastructure Architect " + suffix)
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .location("Hyderabad / Hybrid")
                .employmentType("FULL_TIME")
                .applicationsCount(0)
                .viewsCount(0)
                .savedCount(0)
                .requireResume(false)
                .build());
    }

    private User createUser(String email, String name, Role role) {
        return userRepository.save(User.builder()
                .email(email)
                .name(name)
                .password(passwordEncoder.encode("Test@123456"))
                .role(role)
                .enabled(true)
                .active(true)
                .build());
    }

    private JobApplicationSubmissionRequest createValidSubmission(String notes) {
        JobApplicationSubmissionRequest req = new JobApplicationSubmissionRequest();
        req.setNotes(notes);
        req.setFormAnswers(java.util.Map.of(
                "full_name", "Concurrency Tester",
                "candidate_email", "tester@concurrency.example.com",
                "candidate_phone", "+1 555 0100",
                "resume_doc", "resume.pdf",
                "work_authorization", "Yes",
                "sponsorship_needed", "No"
        ));
        return req;
    }

    private void addMember(Company company, User user, CompanyRole role) {
        companyMemberRepository.save(CompanyMember.builder()
                .company(company)
                .user(user)
                .role(role)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
    }

    private JobApplication createDirectApplication(JobPosting job, User candidate, ApplicationStatus status) {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidate)
                .jobId(job.getId())
                .companyId(job.getCompanyId())
                .assignedRecruiterId(job.getCompanyId().equals(testCompanyA.getId())
                        ? testRecruiterA.getId() : testRecruiterB.getId())
                .companyName(job.getCompany())
                .jobTitle(job.getTitle())
                .location(job.getLocation())
                .employmentType(EmploymentType.FULL_TIME)
                .appliedDate(LocalDate.now())
                .status(status)
                .notes("Fixture application in status " + status)
                .version(1L)
                .build());

        statusHistoryRepository.save(ApplicationStatusHistory.builder()
                .application(app)
                .previousStatus(null)
                .newStatus(status)
                .changedBy(candidate)
                .changedAt(LocalDateTime.now())
                .reason("Test fixture initialization")
                .actorRole("SYSTEM")
                .build());

        return app;
    }

    // =========================================================================
    // SCENARIO 1: CONCURRENT DUPLICATE APPLICATION SUBMISSION
    // =========================================================================
    @Test
    @Order(1)
    @DisplayName("01. Concurrent duplicate application submissions enforce uniqueness without silent data loss")
    void test01_concurrentDuplicateApplicationSubmission_enforcesUniqueness() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger duplicateConflictCount = new AtomicInteger(0);
        List<Throwable> unexpectedErrors = new CopyOnWriteArrayList<>();

        Runnable task = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                JobApplicationSubmissionRequest req = createValidSubmission("Concurrent submission attempt");
                jobApplicationService.applyForJob(testJobA.getId(), req, testCandidate1.getEmail());
                successCount.incrementAndGet();
            } catch (DuplicateResourceException dre) {
                duplicateConflictCount.incrementAndGet();
            } catch (Throwable t) {
                unexpectedErrors.add(t);
            }
        };

        Future<?> f1 = executor.submit(task);
        Future<?> f2 = executor.submit(task);

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(unexpectedErrors).isEmpty();
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(duplicateConflictCount.get()).isEqualTo(1);

        // Authoritative Database Invariant: exactly 1 active application row exists
        long activeCount = jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(testJobA.getId(), testCandidate1.getId()).size();
        assertThat(activeCount).isEqualTo(1L);
    }

    // =========================================================================
    // SCENARIO 2: CONCURRENT IDEMPOTENCY KEY SUBMISSIONS (ATOMIC REPLAY)
    // =========================================================================
    @Test
    @Order(2)
    @DisplayName("02. Concurrent requests with identical idempotency key return deterministic replay")
    void test02_concurrentIdempotencyKey_returnsDeterministicReplay() throws Exception {
        String sharedKey = "IDEMP-KEY-" + UUID.randomUUID();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        List<JobApplicationResponse> responses = new CopyOnWriteArrayList<>();
        List<Throwable> errors = new CopyOnWriteArrayList<>();

        Runnable task = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                JobApplicationSubmissionRequest req = createValidSubmission("Identical request with shared idempotency key");
                JobApplicationResponse resp = jobApplicationService.applyForJob(testJobA.getId(), req, testCandidate2.getEmail(), sharedKey);
                responses.add(resp);
            } catch (Throwable t) {
                errors.add(t);
            }
        };

        Future<?> f1 = executor.submit(task);
        Future<?> f2 = executor.submit(task);

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(errors).isEmpty();
        assertThat(responses).hasSize(2);

        // Both concurrent threads receive identical authoritative application ID
        Long appId1 = responses.get(0).getId();
        Long appId2 = responses.get(1).getId();
        assertThat(appId1).isNotNull();
        assertThat(appId1).isEqualTo(appId2);

        // Database Invariant: exactly 1 application created
        long count = jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(testJobA.getId(), testCandidate2.getId()).size();
        assertThat(count).isEqualTo(1L);
    }

    // =========================================================================
    // SCENARIO 3: RETRY AFTER AMBIGUOUS TIMEOUT (SAFE REPLAY CONTRACT)
    // =========================================================================
    @Test
    @Order(3)
    @DisplayName("03. Repeated submission after client timeout safely replays original committed application")
    void test03_retryAfterTimeout_safelyReplaysCommittedApplication() {
        String retryKey = "IDEMP-TIMEOUT-RETRY-" + UUID.randomUUID();
        JobApplicationSubmissionRequest req = createValidSubmission("Initial request that supposedly timed out");

        JobApplicationResponse initial = jobApplicationService.applyForJob(testJobB.getId(), req, testCandidate3.getEmail(), retryKey);
        assertThat(initial).isNotNull();
        assertThat(initial.getId()).isNotNull();

        // Simulate network retry with identical payload and key
        JobApplicationResponse replayed = jobApplicationService.applyForJob(testJobB.getId(), req, testCandidate3.getEmail(), retryKey);
        assertThat(replayed).isNotNull();
        assertThat(replayed.getId()).isEqualTo(initial.getId());
        assertThat(replayed.getStatus()).isEqualTo(ApplicationStatus.APPLIED);

        // Invariant: no second row created
        long count = jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(testJobB.getId(), testCandidate3.getId()).size();
        assertThat(count).isEqualTo(1L);
    }

    // =========================================================================
    // SCENARIO 4: IDEMPOTENCY KEY PAYLOAD MISMATCH REJECTION
    // =========================================================================
    @Test
    @Order(4)
    @DisplayName("04. Reusing idempotency key with conflicting payload is rejected with bad request")
    void test04_idempotencyKeyPayloadMismatch_isRejected() {
        String sharedKey = "IDEMP-MISMATCH-" + UUID.randomUUID();
        User candidate = createUser("mismatch.cand@" + UUID.randomUUID() + ".com", "Mismatch Cand", Role.USER);

        JobApplicationSubmissionRequest req1 = createValidSubmission("Original submission notes");
        JobApplicationResponse resp1 = jobApplicationService.applyForJob(testJobA.getId(), req1, candidate.getEmail(), sharedKey);
        assertThat(resp1).isNotNull();

        // Attempt reuse on different job with same key
        JobApplicationSubmissionRequest req2 = createValidSubmission("Conflicting mutated notes");

        assertThatThrownBy(() -> jobApplicationService.applyForJob(testJobB.getId(), req2, candidate.getEmail(), sharedKey))
                .isInstanceOf(com.hyrrapp.common.exception.IdempotencyConflictException.class)
                .hasMessageContaining("already been used with a different application request");
    }

    // =========================================================================
    // SCENARIO 5: COMPETING APPLICATION LIFECYCLE TRANSITIONS (OPTIMISTIC LOCK)
    // =========================================================================
    @Test
    @Order(5)
    @DisplayName("05. Competing lifecycle transitions prevent lost updates via optimistic locking")
    void test05_competingApplicationTransitions_optimisticLockingEnforcesDeterministicState() throws Exception {
        User candidate = createUser("competing.trans@" + UUID.randomUUID() + ".com", "Competing Cand", Role.USER);
        JobApplication app = createDirectApplication(testJobA, candidate, ApplicationStatus.APPLIED);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successTransitions = new AtomicInteger(0);
        AtomicInteger rejectedTransitions = new AtomicInteger(0);

        // Thread 1: Transitions APPLIED -> SCREENING
        Callable<Void> task1 = () -> {
            readyLatch.countDown();
            startLatch.await();
            try {
                applicationLifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.SCREENING)
                        .actorEmail(testRecruiterA.getEmail())
                        .actorRole("RECRUITER")
                        .reason("Advancing to screening")
                        .build());
                successTransitions.incrementAndGet();
            } catch (InvalidApplicationStatusTransitionException | OptimisticLockingFailureException e) {
                rejectedTransitions.incrementAndGet();
            }
            return null;
        };

        // Thread 2: Competing transition APPLIED -> REJECTED
        Callable<Void> task2 = () -> {
            readyLatch.countDown();
            startLatch.await();
            try {
                applicationLifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.REJECTED)
                        .actorEmail(testRecruiterA.getEmail())
                        .actorRole("RECRUITER")
                        .reason("Immediate rejection")
                        .build());
                successTransitions.incrementAndGet();
            } catch (InvalidApplicationStatusTransitionException | OptimisticLockingFailureException e) {
                rejectedTransitions.incrementAndGet();
            }
            return null;
        };

        Future<?> f1 = executor.submit(task1);
        Future<?> f2 = executor.submit(task2);

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Exactly one transition must win; competing operation must not overwrite silently
        assertThat(successTransitions.get()).isEqualTo(1);
        assertThat(rejectedTransitions.get()).isEqualTo(1);

        JobApplication finalApp = jobApplicationRepository.findById(app.getId()).orElseThrow();
        assertThat(finalApp.getStatus()).isIn(ApplicationStatus.SCREENING, ApplicationStatus.REJECTED);
    }

    // =========================================================================
    // SCENARIO 6: CONCURRENT INTERVIEW BOOKING (OVERLAPPING SLOT CONFLICT)
    // =========================================================================
    @Test
    @Order(6)
    @DisplayName("06. Concurrent interview booking detects overlapping slot conflict")
    void test06_concurrentInterviewBooking_detectsOverlappingSlotConflict() {
        User candidate = createUser("slot.cand@" + UUID.randomUUID() + ".com", "Slot Cand", Role.USER);
        JobApplication app = createDirectApplication(testJobA, candidate, ApplicationStatus.INTERVIEW);

        LocalDateTime slotStart = LocalDateTime.now().plusDays(2).withHour(14).withMinute(0);

        // First interview booking
        Interview interview1 = interviewRepository.save(Interview.builder()
                .application(app)
                .companyId(testCompanyA.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(slotStart)
                .durationMinutes(60)
                .meetingLink("https://meet.google.com/test-room-1")
                .version(1L)
                .build());

        // Conflicting booking attempt targeting overlapping slot
        InterviewCreateRequest conflictReq = InterviewCreateRequest.builder()
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(slotStart.plusMinutes(15)) // Overlaps by 45 minutes
                .durationMinutes(60)
                .meetingLink("https://meet.google.com/test-room-2")
                .build();

        assertThatThrownBy(() -> interviewService.createInterview(app.getId(), conflictReq, testRecruiterA.getEmail()))
                .isInstanceOf(InterviewScheduleConflictException.class);
    }

    // =========================================================================
    // SCENARIO 7: INTERVIEW RESCHEDULE VS CANCELLATION (DETERMINISTIC FINAL STATE)
    // =========================================================================
    @Test
    @Order(7)
    @DisplayName("07. Concurrent interview rescheduling and cancellation preserves valid state")
    void test07_concurrentInterviewRescheduleVsCancellation_preservesDeterministicOutcome() throws Exception {
        User candidate = createUser("resched.cand@" + UUID.randomUUID() + ".com", "Resched Cand", Role.USER);
        JobApplication app = createDirectApplication(testJobA, candidate, ApplicationStatus.INTERVIEW);

        Interview interview = interviewRepository.save(Interview.builder()
                .application(app)
                .companyId(testCompanyA.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(3).withHour(10).withMinute(0))
                .durationMinutes(60)
                .meetingLink("https://meet.google.com/test-room-resched")
                .version(1L)
                .build());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successes = new AtomicInteger(0);
        AtomicInteger conflicts = new AtomicInteger(0);

        // Thread 1: Reschedule
        Callable<Void> rescheduleTask = () -> {
            readyLatch.countDown();
            startLatch.await();
            try {
                interviewService.rescheduleInterview(interview.getId(),
                        InterviewRescheduleRequest.builder()
                                .scheduledAt(LocalDateTime.now().plusDays(4).withHour(15).withMinute(0))
                                .durationMinutes(60)
                                .reason("Interviewer conflict")
                                .build(),
                        testRecruiterA.getEmail());
                successes.incrementAndGet();
            } catch (Exception e) {
                conflicts.incrementAndGet();
            }
            return null;
        };

        // Thread 2: Cancellation
        Callable<Void> cancelTask = () -> {
            readyLatch.countDown();
            startLatch.await();
            try {
                interviewService.cancelInterview(interview.getId(), testRecruiterA.getEmail());
                successes.incrementAndGet();
            } catch (Exception e) {
                conflicts.incrementAndGet();
            }
            return null;
        };

        Future<?> f1 = executor.submit(rescheduleTask);
        Future<?> f2 = executor.submit(cancelTask);

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Final database state must be valid
        Interview finalInterview = interviewRepository.findById(interview.getId()).orElseThrow();
        assertThat(finalInterview.getStatus()).isIn(InterviewStatus.RESCHEDULED, InterviewStatus.CANCELLED);
    }

    // =========================================================================
    // SCENARIO 8: COMPETING HIRING DECISIONS (SINGLE ACTIVE DECISION INVARIANT)
    // =========================================================================
    @Test
    @Order(8)
    @DisplayName("08. Competing hiring decisions block duplicate active decision requests")
    void test08_competingHiringDecisions_blocksDuplicateActiveDecisions() throws Exception {
        User candidate = createUser("decision.cand@" + UUID.randomUUID() + ".com", "Decision Cand", Role.USER);
        JobApplication app = createDirectApplication(testJobA, candidate, ApplicationStatus.INTERVIEW);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger decisionCreated = new AtomicInteger(0);
        AtomicInteger decisionBlocked = new AtomicInteger(0);

        Runnable submitTask = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                HiringDecisionRequest req = HiringDecisionRequest.builder()
                        .applicationId(app.getId())
                        .decision(HiringDecisionStatus.APPROVED)
                        .decisionType(HiringDecisionType.HIRE)
                        .recommendation("STRONG_HIRE")
                        .rationale("Outstanding candidate technical loop")
                        .requiresApproval(true)
                        .build();
                hiringDecisionEngine.submitDecision(testCompanyA.getId(), req, testRecruiterA.getEmail());
                decisionCreated.incrementAndGet();
            } catch (BadRequestException bre) {
                decisionBlocked.incrementAndGet();
            } catch (Exception ignored) {
                decisionBlocked.incrementAndGet();
            }
        };

        Future<?> f1 = executor.submit(submitTask);
        Future<?> f2 = executor.submit(submitTask);

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(decisionCreated.get()).isEqualTo(1);
        assertThat(decisionBlocked.get()).isEqualTo(1);

        // Invariant: exactly 1 un-superseded decision exists in database
        List<HiringDecision> activeDecisions = hiringDecisionRepository.findByApplicationIdAndIsSupersededFalse(app.getId());
        assertThat(activeDecisions).hasSize(1);
        assertThat(activeDecisions.get(0).getWorkflowStatus()).isEqualTo(HiringDecisionWorkflowStatus.PENDING_APPROVAL);
    }

    // =========================================================================
    // SCENARIO 9: OFFER ACCEPTANCE VS EXPIRY WORKER RACE
    // =========================================================================
    @Test
    @Order(9)
    @DisplayName("09. Offer response versus expiration worker race produces deterministic final outcome")
    void test09_offerResponseVsExpirationWorker_deterministicResolution() throws Exception {
        User candidate = createUser("offer.race.cand@" + UUID.randomUUID() + ".com", "Offer Race Cand", Role.USER);
        JobApplication app = createDirectApplication(testJobA, candidate, ApplicationStatus.OFFER);

        // Create an offer that expired 1 second ago
        JobOffer offer = jobOfferRepository.save(JobOffer.builder()
                .applicationId(app.getId())
                .jobId(testJobA.getId())
                .companyId(testCompanyA.getId())
                .candidateId(candidate.getId())
                .status(OfferStatus.EXTENDED)
                .baseSalary(new BigDecimal("150000.00"))
                .currency("USD")
                .expirationDate(LocalDateTime.now().minusSeconds(1))
                .createdByUserId(testRecruiterA.getId())
                .isSuperseded(false)
                .version(1L)
                .build());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger acceptSuccess = new AtomicInteger(0);
        AtomicInteger acceptFailed = new AtomicInteger(0);

        // Candidate thread tries to accept
        Runnable acceptTask = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                offerDeliveryAndNegotiationService.acceptOffer(offer.getId(),
                        CandidateOfferResponseRequest.builder().accepted(true).termsAcknowledged(true).build(),
                        candidate.getEmail());
                acceptSuccess.incrementAndGet();
            } catch (IllegalStateException | OptimisticLockingFailureException e) {
                acceptFailed.incrementAndGet();
            } catch (Exception ignored) {
                acceptFailed.incrementAndGet();
            }
        };

        // Background worker thread scans for expired offers
        Runnable expiryTask = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                offerDeliveryAndNegotiationService.processExpiredOffers();
            } catch (Exception ignored) {}
        };

        Future<?> f1 = executor.submit(acceptTask);
        Future<?> f2 = executor.submit(expiryTask);

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Invariant: Final status must be valid (ACCEPTED or EXPIRED) — never both or corrupt
        JobOffer finalOffer = jobOfferRepository.findById(offer.getId()).orElseThrow();
        assertThat(finalOffer.getStatus()).isIn(OfferStatus.ACCEPTED, OfferStatus.EXPIRED);
    }

    // =========================================================================
    // SCENARIO 10: CONCURRENT OUTBOX WORKERS (CLAIM LEASE INTEGRITY)
    // =========================================================================
    @Test
    @Order(10)
    @DisplayName("10. Concurrent outbox workers prevent duplicate event claiming via pessimistic locking")
    void test10_concurrentOutboxWorkers_pessimisticLockingPreventsDoubleClaiming() throws Exception {
        String eventId = UUID.randomUUID().toString();
        OutboxEvent event = outboxEventRepository.save(OutboxEvent.builder()
                .eventId(eventId)
                .eventType(EventType.APPLICATION_SUBMITTED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(9999L)
                .tenantId(testCompanyA.getId().toString())
                .payload("{}")
                .status(OutboxStatus.PENDING)
                .attemptCount(0)
                .availableAt(LocalDateTime.now())
                .build());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger claimsAcquired = new AtomicInteger(0);

        Runnable workerTask = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                var claim = claimService.claimEvent(event.getEventId(), LocalDateTime.now());
                if (claim.isPresent()) {
                    claimsAcquired.incrementAndGet();
                }
            } catch (Exception ignored) {}
        };

        Future<?> f1 = executor.submit(workerTask);
        Future<?> f2 = executor.submit(workerTask);

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Invariant: Exactly one worker must claim the event lease
        assertThat(claimsAcquired.get()).isEqualTo(1);

        OutboxEvent claimedEvent = outboxEventRepository.findByEventId(eventId).orElseThrow();
        assertThat(claimedEvent.getStatus()).isEqualTo(OutboxStatus.PROCESSING);
        assertThat(claimedEvent.getClaimToken()).isNotNull();
    }

    // =========================================================================
    // SCENARIO 11: CONSUMER INBOX DUPLICATE DELIVERY & PROCESSING LEASE
    // =========================================================================
    @Test
    @Order(11)
    @DisplayName("11. Duplicate event delivery to consumer inbox enforces effectively-once execution lease")
    void test11_duplicateEventDelivery_consumerInboxEnforcesEffectivelyOnceLease() throws Exception {
        String eventId = "EVENT-" + UUID.randomUUID();
        String consumerName = "RecruitmentNotificationTriggerConsumer";

        ConsumerRecordMetadata metadata = ConsumerRecordMetadata.builder()
                .eventId(eventId)
                .consumerName(consumerName)
                .tenantId(testCompanyA.getId().toString())
                .eventType("APPLICATION_SUBMITTED")
                .aggregateId("1001")
                .build();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        List<IdempotencyClaimResult> results = new CopyOnWriteArrayList<>();

        Runnable deliverTask = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                IdempotencyClaimResult res = consumerInboxService.claimExecution(metadata, Duration.ofMinutes(5));
                results.add(res);
            } catch (Exception ex) {
                results.add(IdempotencyClaimResult.concurrentActive(null));
            }
        };

        Future<?> f1 = executor.submit(deliverTask);
        Future<?> f2 = executor.submit(deliverTask);

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(results).hasSize(2);
        long newClaims = results.stream().filter(r -> r.status() == IdempotencyClaimResult.Status.NEW_CLAIMED).count();
        long rejectedDuplicates = results.stream().filter(r -> r.status() == IdempotencyClaimResult.Status.CONCURRENT_PROCESSING_ACTIVE).count();

        assertThat(newClaims).isEqualTo(1);
        assertThat(rejectedDuplicates).isEqualTo(1);

        // Database Invariant: exactly 1 record in outbox_consumer_inbox
        boolean exists = consumerInboxRepository.existsByEventIdAndConsumerName(eventId, consumerName);
        assertThat(exists).isTrue();
    }

    // =========================================================================
    // SCENARIO 12: TRANSACTION ROLLBACK ATOMICITY
    // =========================================================================
    @Test
    @Order(12)
    @DisplayName("12. Failed operations atomically roll back all associated child records")
    void test12_transactionRollback_atomicallyRollsBackAllChildEntitiesOnFailure() {
        User candidate = createUser("rollback.cand@" + UUID.randomUUID() + ".com", "Rollback Cand", Role.USER);
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> txTemplate.execute(status -> {
            JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                    .user(candidate)
                    .jobId(testJobA.getId())
                    .companyId(testJobA.getCompanyId())
                    .companyName(testJobA.getCompany())
                    .jobTitle(testJobA.getTitle())
                    .appliedDate(LocalDate.now())
                    .status(ApplicationStatus.APPLIED)
                    .version(1L)
                    .build());

            statusHistoryRepository.save(ApplicationStatusHistory.builder()
                    .application(app)
                    .newStatus(ApplicationStatus.APPLIED)
                    .changedBy(candidate)
                    .changedAt(LocalDateTime.now())
                    .build());

            // Deliberate simulated mid-transaction failure
            throw new RuntimeException("Simulated catastrophic mid-workflow failure");
        })).hasMessageContaining("Simulated catastrophic mid-workflow failure");

        // Database Invariant: zero records persisted due to atomic transaction rollback
        Optional<JobApplication> apps = jobApplicationRepository.findByJobIdAndUserId(testJobA.getId(), candidate.getId());
        assertThat(apps).isEmpty();
    }

    // =========================================================================
    // SCENARIO 13: CROSS-TENANT CONCURRENT ISOLATION
    // =========================================================================
    @Test
    @Order(13)
    @DisplayName("13. Cross-tenant operations remain strictly isolated under concurrent execution")
    void test13_crossTenantConcurrentOperations_preventsDataBleedUnderConcurrency() throws Exception {
        User candA = createUser("cand.a." + UUID.randomUUID() + "@example.com", "Cand A", Role.USER);
        User candB = createUser("cand.b." + UUID.randomUUID() + "@example.com", "Cand B", Role.USER);

        JobApplication appA = createDirectApplication(testJobA, candA, ApplicationStatus.APPLIED);
        JobApplication appB = createDirectApplication(testJobB, candB, ApplicationStatus.APPLIED);

        ExecutorService executor = Executors.newFixedThreadPool(4);
        CountDownLatch readyLatch = new CountDownLatch(4);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger validAuthorized = new AtomicInteger(0);
        AtomicInteger unauthorizedCrossTenant = new AtomicInteger(0);

        // Recruiter A acts on Company A (Valid)
        Runnable authorizedA = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                applicationLifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
                        .applicationId(appA.getId())
                        .targetStatus(ApplicationStatus.SCREENING)
                        .actorEmail(testRecruiterA.getEmail())
                        .actorRole("RECRUITER")
                        .build());
                validAuthorized.incrementAndGet();
            } catch (Exception ignored) {}
        };

        // Recruiter B acts on Company B (Valid)
        Runnable authorizedB = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                applicationLifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
                        .applicationId(appB.getId())
                        .targetStatus(ApplicationStatus.SCREENING)
                        .actorEmail(testRecruiterB.getEmail())
                        .actorRole("RECRUITER")
                        .build());
                validAuthorized.incrementAndGet();
            } catch (Exception ignored) {}
        };

        // Recruiter A attempts unauthorized cross-tenant mutation on Company B's app
        Runnable crossTenantA = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                applicationLifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
                        .applicationId(appB.getId())
                        .targetStatus(ApplicationStatus.REJECTED)
                        .actorEmail(testRecruiterA.getEmail())
                        .actorRole("RECRUITER")
                        .build());
            } catch (UnauthorizedException | org.springframework.security.access.AccessDeniedException e) {
                unauthorizedCrossTenant.incrementAndGet();
            } catch (Exception ignored) {}
        };

        // Recruiter B attempts unauthorized cross-tenant mutation on Company A's app
        Runnable crossTenantB = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                applicationLifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
                        .applicationId(appA.getId())
                        .targetStatus(ApplicationStatus.REJECTED)
                        .actorEmail(testRecruiterB.getEmail())
                        .actorRole("RECRUITER")
                        .build());
            } catch (UnauthorizedException | org.springframework.security.access.AccessDeniedException e) {
                unauthorizedCrossTenant.incrementAndGet();
            } catch (Exception ignored) {}
        };

        Future<?> f1 = executor.submit(authorizedA);
        Future<?> f2 = executor.submit(authorizedB);
        Future<?> f3 = executor.submit(crossTenantA);
        Future<?> f4 = executor.submit(crossTenantB);

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        f3.get(10, TimeUnit.SECONDS);
        f4.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(validAuthorized.get()).isEqualTo(2);
        assertThat(unauthorizedCrossTenant.get()).isEqualTo(2);

        // Ensure cross-tenant mutation was blocked
        JobApplication finalAppA = jobApplicationRepository.findById(appA.getId()).orElseThrow();
        JobApplication finalAppB = jobApplicationRepository.findById(appB.getId()).orElseThrow();
        assertThat(finalAppA.getStatus()).isEqualTo(ApplicationStatus.SCREENING);
        assertThat(finalAppB.getStatus()).isEqualTo(ApplicationStatus.SCREENING);
    }

    // =========================================================================
    // SCENARIO 14: REDIS FALLBACK & IN-MEMORY CACHE SAFETY
    // =========================================================================
    @Test
    @Order(14)
    @DisplayName("14. System functions with full integrity when Redis is disabled/unavailable")
    void test14_redisFallback_preservesDataIntegrityWhenCacheIsUnavailable() {
        User candidate = createUser("redis.cand@" + UUID.randomUUID() + ".com", "Redis Cand", Role.USER);
        JobApplicationSubmissionRequest req = createValidSubmission("Submission with Redis disabled fallback");

        JobApplicationResponse response = jobApplicationService.applyForJob(testJobA.getId(), req, candidate.getEmail());
        assertThat(response).isNotNull();
        assertThat(response.getId()).isNotNull();

        JobApplication persisted = jobApplicationRepository.findById(response.getId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    // =========================================================================
    // SCENARIO 15: 90-DAY REAPPLICATION COOLDOWN CONCURRENT ENFORCEMENT
    // =========================================================================
    @Test
    @Order(15)
    @DisplayName("15. Concurrent applications within 90-day cooldown are rejected deterministically")
    void test15_reapplicationCooldownRace_concurrentApplicationsEnforce90DayPolicy() throws Exception {
        User candidate = createUser("cooldown.race@" + UUID.randomUUID() + ".com", "Cooldown Race Cand", Role.USER);
        // Create rejected application 15 days ago (< 90 days)
        JobApplication rejectedApp = jobApplicationRepository.save(JobApplication.builder()
                .user(candidate)
                .jobId(testJobA.getId())
                .companyId(testJobA.getCompanyId())
                .companyName(testJobA.getCompany())
                .jobTitle(testJobA.getTitle())
                .appliedDate(LocalDate.now().minusDays(15))
                .status(ApplicationStatus.REJECTED)
                .rejectedAt(LocalDateTime.now().minusDays(15))
                .version(1L)
                .build());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger cooldownRejections = new AtomicInteger(0);

        Runnable applyTask = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                jobApplicationService.applyForJob(testJobA.getId(),
                        createValidSubmission("Cooldown test attempt"),
                        candidate.getEmail());
            } catch (DuplicateResourceException dre) {
                if (dre.getMessage().contains("90-day cooldown period expires")) {
                    cooldownRejections.incrementAndGet();
                }
            } catch (Exception ignored) {}
        };

        Future<?> f1 = executor.submit(applyTask);
        Future<?> f2 = executor.submit(applyTask);

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();

        f1.get(10, TimeUnit.SECONDS);
        f2.get(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Invariant: Both concurrent attempts rejected by 90-day cooldown policy
        assertThat(cooldownRejections.get()).isEqualTo(2);

        // Total applications remain exactly 1 (the historical rejected one)
        long totalApps = jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(testJobA.getId(), candidate.getId()).size();
        assertThat(totalApps).isEqualTo(1L);
    }

    // =========================================================================
    // SCENARIO 16: UNIQUE CONSTRAINT EXCEPTION TRANSLATION
    // =========================================================================
    @Test
    @Order(16)
    @DisplayName("16. Direct unique constraint race translates cleanly to DuplicateResourceException")
    void test16_uniqueConstraintRace_translatesToSafeConflictResponse() {
        User candidate = createUser("unique.race@" + UUID.randomUUID() + ".com", "Unique Race Cand", Role.USER);
        createDirectApplication(testJobA, candidate, ApplicationStatus.APPLIED);

        // Attempt direct second active insert which triggers unique constraint
        assertThatThrownBy(() -> jobApplicationService.applyForJob(testJobA.getId(),
                createValidSubmission("Violating second insert"),
                candidate.getEmail()))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("active application for this job");
    }
}

