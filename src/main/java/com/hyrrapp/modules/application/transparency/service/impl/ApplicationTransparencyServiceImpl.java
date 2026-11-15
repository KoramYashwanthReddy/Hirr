package com.hyrrapp.modules.application.transparency.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.transparency.dto.*;
import com.hyrrapp.modules.application.transparency.entity.ApplicationResponseCommitment;
import com.hyrrapp.modules.application.transparency.enums.CandidateTimelineEventType;
import com.hyrrapp.modules.application.transparency.enums.CommitmentStatus;
import com.hyrrapp.modules.application.transparency.enums.CommitmentType;
import com.hyrrapp.modules.application.transparency.repository.ApplicationResponseCommitmentRepository;
import com.hyrrapp.modules.application.transparency.service.ApplicationTransparencyService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto;
import com.hyrrapp.modules.jobs.responsiveness.service.JobResponsivenessSignalService;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ApplicationTransparencyServiceImpl implements ApplicationTransparencyService {

    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationResponseCommitmentRepository commitmentRepository;
    private final ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private final UserRepository userRepository;
    private final ObjectProvider<InterviewRepository> interviewRepositoryProvider;
    private final ObjectProvider<JobOfferRepository> jobOfferRepositoryProvider;
    private final ObjectProvider<ApplicationStatusHistoryRepository> statusHistoryRepositoryProvider;
    private final ObjectProvider<JobResponsivenessSignalService> responsivenessSignalServiceProvider;
    private final ObjectProvider<JobPostingRepository> jobPostingRepositoryProvider;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired
    public ApplicationTransparencyServiceImpl(
            JobApplicationRepository jobApplicationRepository,
            ApplicationResponseCommitmentRepository commitmentRepository,
            ApplicationRecruiterAuthorization applicationRecruiterAuthorization,
            UserRepository userRepository,
            ObjectProvider<InterviewRepository> interviewRepositoryProvider,
            ObjectProvider<JobOfferRepository> jobOfferRepositoryProvider,
            ObjectProvider<ApplicationStatusHistoryRepository> statusHistoryRepositoryProvider,
            ObjectProvider<JobResponsivenessSignalService> responsivenessSignalServiceProvider,
            ObjectProvider<JobPostingRepository> jobPostingRepositoryProvider,
            ObjectMapper objectMapper) {
        this.jobApplicationRepository = jobApplicationRepository;
        this.commitmentRepository = commitmentRepository;
        this.applicationRecruiterAuthorization = applicationRecruiterAuthorization;
        this.userRepository = userRepository;
        this.interviewRepositoryProvider = interviewRepositoryProvider;
        this.jobOfferRepositoryProvider = jobOfferRepositoryProvider;
        this.statusHistoryRepositoryProvider = statusHistoryRepositoryProvider;
        this.responsivenessSignalServiceProvider = responsivenessSignalServiceProvider;
        this.jobPostingRepositoryProvider = jobPostingRepositoryProvider;
        this.objectMapper = objectMapper;
    }

    // Overloaded constructor for tests without statusHistoryRepositoryProvider
    public ApplicationTransparencyServiceImpl(
            JobApplicationRepository jobApplicationRepository,
            ApplicationResponseCommitmentRepository commitmentRepository,
            ApplicationRecruiterAuthorization applicationRecruiterAuthorization,
            UserRepository userRepository,
            ObjectProvider<InterviewRepository> interviewRepositoryProvider,
            ObjectProvider<JobOfferRepository> jobOfferRepositoryProvider,
            ObjectMapper objectMapper) {
        this(jobApplicationRepository, commitmentRepository, applicationRecruiterAuthorization,
                userRepository, interviewRepositoryProvider, jobOfferRepositoryProvider, null, null, null, objectMapper);
    }

    // Overloaded constructor for tests with statusHistoryRepositoryProvider
    public ApplicationTransparencyServiceImpl(
            JobApplicationRepository jobApplicationRepository,
            ApplicationResponseCommitmentRepository commitmentRepository,
            ApplicationRecruiterAuthorization applicationRecruiterAuthorization,
            UserRepository userRepository,
            ObjectProvider<InterviewRepository> interviewRepositoryProvider,
            ObjectProvider<JobOfferRepository> jobOfferRepositoryProvider,
            ObjectProvider<ApplicationStatusHistoryRepository> statusHistoryRepositoryProvider,
            ObjectMapper objectMapper) {
        this(jobApplicationRepository, commitmentRepository, applicationRecruiterAuthorization,
                userRepository, interviewRepositoryProvider, jobOfferRepositoryProvider, statusHistoryRepositoryProvider, null, null, objectMapper);
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationTransparencySummaryDto getApplicationTransparency(Long applicationId, String actorEmail) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        // Verify authorization: either candidate owner or authorized recruitment team member
        boolean isCandidate = isCandidateOwner(application, actorEmail);
        if (!isCandidate) {
            try {
                applicationRecruiterAuthorization.authorizeApplication(application, actorEmail, "VIEW_APPLICATION");
            } catch (Exception ex) {
                log.warn("Access denied for actor {} to application transparency #{}", actorEmail, applicationId);
                throw new AccessDeniedException("You are not authorized to view this application");
            }
        }

        // Canonical Status Human Explanations
        ApplicationStatus status = application.getStatus() != null ? application.getStatus() : ApplicationStatus.APPLIED;
        String statusTitle = resolveStatusTitle(status);
        String statusExplanation = resolveStatusExplanation(status);
        String nextStep = resolveExpectedNextStep(status);

        // Fetch Commitments
        List<ApplicationResponseCommitment> allCommitments =
                commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId);

        List<ResponseCommitmentDto> commitmentDtos = allCommitments.stream()
                .map(ResponseCommitmentDto::fromEntity)
                .collect(Collectors.toList());

        // Resolve Active Commitment (most recent UPCOMING or REVISED)
        ResponseCommitmentDto activeCommitment = commitmentDtos.stream()
                .filter(c -> c.getStatus() == CommitmentStatus.UPCOMING || c.getStatus() == CommitmentStatus.REVISED)
                .findFirst()
                .orElse(null);

        // Build Candidate Timeline (strict confidentiality filtering: no internal scorecards/notes)
        List<CandidateTimelineEventDto> timeline = buildCandidateTimeline(application, allCommitments);

        // Form answers parsing
        Map<String, Object> formAnswers = parseFormAnswers(application.getFormAnswersJson());

        // Permitted actions
        CandidatePermittedActionsDto permittedActions = CandidatePermittedActionsDto.builder()
                .canWithdraw(!status.isTerminal())
                .canViewInterviews(status == ApplicationStatus.INTERVIEW || status == ApplicationStatus.SHORTLISTED)
                .canViewOffer(status == ApplicationStatus.OFFER || status == ApplicationStatus.HIRED)
                .canDownloadResume(application.getResumeDocumentId() != null)
                .build();

        // Module 40: Contextual Next Steps
        List<ApplicationNextStepDto> nextSteps = resolveNextSteps(application, allCommitments, status);

        // Module 40: Authoritative Deadlines & Scheduled Events
        List<ApplicationDeadlineDto> deadlines = resolveDeadlines(application, allCommitments, status);

        boolean hasConfirmedDeadlines = deadlines.stream().anyMatch(ApplicationDeadlineDto::isConfirmed);
        ApplicationDeadlineDto primaryDeadline = deadlines.stream()
                .filter(d -> d.isConfirmed() && ("UPCOMING".equals(d.getStatus()) || "APPROACHING".equals(d.getStatus()) || "DUE".equals(d.getStatus())))
                .findFirst()
                .orElse(deadlines.stream().filter(ApplicationDeadlineDto::isConfirmed).findFirst().orElse(deadlines.isEmpty() ? null : deadlines.get(0)));

        // Module 38/40: Historical Responsiveness Track Record
        JobResponsivenessSignalDto historicalResponsiveness = resolveHistoricalResponsiveness(application.getJobId());

        // Module 40: Data Provenance Indicators
        List<DataProvenanceIndicatorDto> provenanceIndicators = resolveProvenanceIndicators(status, activeCommitment, hasConfirmedDeadlines, historicalResponsiveness);

        return ApplicationTransparencySummaryDto.builder()
                .applicationId(application.getId())
                .jobId(application.getJobId())
                .jobTitle(application.getJobTitle())
                .companyName(application.getCompanyName())
                .companyId(application.getCompanyId())
                .canonicalStatus(status)
                .statusTitle(statusTitle)
                .statusExplanation(statusExplanation)
                .expectedNextStep(nextStep)
                .activeCommitment(activeCommitment)
                .commitmentHistory(commitmentDtos)
                .timeline(timeline)
                .permittedActions(permittedActions)
                .appliedDate(application.getAppliedDate())
                .createdAt(application.getCreatedAt())
                .updatedAt(application.getUpdatedAt())
                .location(application.getLocation())
                .employmentType(application.getEmploymentType() != null ? application.getEmploymentType().name() : null)
                .salary(application.getSalary())
                .formattedSalary(application.getSalary() != null ? "$" + application.getSalary() : null)
                .resumeDocumentId(application.getResumeDocumentId())
                .formAnswers(formAnswers)
                .isTerminal(status.isTerminal())
                .nextSteps(nextSteps)
                .deadlines(deadlines)
                .primaryDeadline(primaryDeadline)
                .hasConfirmedDeadlines(hasConfirmedDeadlines)
                .historicalResponsiveness(historicalResponsiveness)
                .provenanceIndicators(provenanceIndicators)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateTimelineEventDto> getCandidateTimeline(Long applicationId, String actorEmail) {
        return getCandidateTimeline(applicationId, actorEmail, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateTimelineEventDto> getCandidateTimeline(Long applicationId, String actorEmail, Integer page, Integer size) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        boolean isCandidate = isCandidateOwner(application, actorEmail);
        if (!isCandidate) {
            try {
                applicationRecruiterAuthorization.authorizeApplication(application, actorEmail, "VIEW_APPLICATION");
            } catch (Exception ex) {
                log.warn("Access denied for actor {} to application timeline #{}", actorEmail, applicationId);
                throw new AccessDeniedException("You are not authorized to view this application timeline");
            }
        }

        List<ApplicationResponseCommitment> allCommitments =
                commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId);

        List<CandidateTimelineEventDto> events = buildCandidateTimeline(application, allCommitments);

        if (page != null && size != null && page >= 0 && size > 0) {
            int fromIndex = page * size;
            if (fromIndex >= events.size()) {
                return Collections.emptyList();
            }
            int toIndex = Math.min(fromIndex + size, events.size());
            return events.subList(fromIndex, toIndex);
        }

        return events;
    }

    @Override
    @Transactional
    public ResponseCommitmentDto createCommitment(Long applicationId, CreateResponseCommitmentRequest request, String actorEmail) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        Long companyId = applicationRecruiterAuthorization.authorizeApplication(application, actorEmail, "MANAGE_COMMITMENTS");
        User actor = userRepository.findByEmail(actorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", actorEmail));

        if (request.getCommitmentType() == null) {
            throw new BadRequestException("Commitment type is required");
        }
        if (request.getExpectedResponseDate() == null) {
            throw new BadRequestException("Expected response date is required");
        }
        if (request.getCandidateExplanation() == null || request.getCandidateExplanation().isBlank()) {
            throw new BadRequestException("Candidate explanation is required");
        }

        // Cancel previous active commitments if setting a new one
        List<ApplicationResponseCommitment> existing = commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId);
        for (ApplicationResponseCommitment prev : existing) {
            if (prev.getStatus() == CommitmentStatus.UPCOMING || prev.getStatus() == CommitmentStatus.REVISED) {
                prev.setStatus(CommitmentStatus.CANCELLED);
                prev.setRevisionReason("Superseded by new commitment: " + request.getCommitmentType().getDisplayName());
                commitmentRepository.save(prev);
            }
        }

        ApplicationResponseCommitment commitment = ApplicationResponseCommitment.builder()
                .application(application)
                .companyId(companyId)
                .createdBy(actor)
                .commitmentType(request.getCommitmentType())
                .expectedResponseDate(request.getExpectedResponseDate())
                .status(CommitmentStatus.UPCOMING)
                .candidateExplanation(request.getCandidateExplanation().trim())
                .revisionCount(0)
                .build();

        ApplicationResponseCommitment saved = commitmentRepository.save(commitment);
        log.info("Created response commitment #{} for application #{} by {}", saved.getId(), applicationId, actorEmail);
        return ResponseCommitmentDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ResponseCommitmentDto reviseCommitment(Long commitmentId, ReviseResponseCommitmentRequest request, String actorEmail) {
        ApplicationResponseCommitment commitment = commitmentRepository.findById(commitmentId)
                .orElseThrow(() -> new ResourceNotFoundException("ApplicationResponseCommitment", "id", commitmentId));

        applicationRecruiterAuthorization.authorizeApplication(commitment.getApplication(), actorEmail, "MANAGE_COMMITMENTS");

        if (request.getNewExpectedResponseDate() == null) {
            throw new BadRequestException("New expected response date is required");
        }
        if (request.getRevisionReason() == null || request.getRevisionReason().isBlank()) {
            throw new BadRequestException("Revision reason is required");
        }

        commitment.setPreviousExpectedDate(commitment.getExpectedResponseDate());
        commitment.setExpectedResponseDate(request.getNewExpectedResponseDate());
        commitment.setRevisionReason(request.getRevisionReason().trim());
        if (request.getCandidateExplanation() != null && !request.getCandidateExplanation().isBlank()) {
            commitment.setCandidateExplanation(request.getCandidateExplanation().trim());
        }
        commitment.setRevisionCount(commitment.getRevisionCount() != null ? commitment.getRevisionCount() + 1 : 1);
        commitment.setStatus(CommitmentStatus.UPCOMING);

        ApplicationResponseCommitment updated = commitmentRepository.save(commitment);
        log.info("Revised response commitment #{} for application #{} by {}", commitmentId, commitment.getApplication().getId(), actorEmail);
        return ResponseCommitmentDto.fromEntity(updated);
    }

    @Override
    @Transactional
    public ResponseCommitmentDto fulfillCommitment(Long commitmentId, String actorEmail) {
        ApplicationResponseCommitment commitment = commitmentRepository.findById(commitmentId)
                .orElseThrow(() -> new ResourceNotFoundException("ApplicationResponseCommitment", "id", commitmentId));

        applicationRecruiterAuthorization.authorizeApplication(commitment.getApplication(), actorEmail, "MANAGE_COMMITMENTS");

        commitment.setStatus(CommitmentStatus.MET);
        commitment.setMetAt(LocalDateTime.now());

        ApplicationResponseCommitment updated = commitmentRepository.save(commitment);
        log.info("Fulfilled response commitment #{} for application #{} by {}", commitmentId, commitment.getApplication().getId(), actorEmail);
        return ResponseCommitmentDto.fromEntity(updated);
    }

    @Override
    @Transactional
    public ResponseCommitmentDto cancelCommitment(Long commitmentId, String reason, String actorEmail) {
        ApplicationResponseCommitment commitment = commitmentRepository.findById(commitmentId)
                .orElseThrow(() -> new ResourceNotFoundException("ApplicationResponseCommitment", "id", commitmentId));

        applicationRecruiterAuthorization.authorizeApplication(commitment.getApplication(), actorEmail, "MANAGE_COMMITMENTS");

        commitment.setStatus(CommitmentStatus.CANCELLED);
        commitment.setCancelledAt(LocalDateTime.now());
        if (reason != null && !reason.isBlank()) {
            commitment.setRevisionReason(reason.trim());
        }

        ApplicationResponseCommitment updated = commitmentRepository.save(commitment);
        log.info("Cancelled response commitment #{} for application #{} by {}", commitmentId, commitment.getApplication().getId(), actorEmail);
        return ResponseCommitmentDto.fromEntity(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResponseCommitmentDto> getCommitmentsForApplication(Long applicationId, String actorEmail) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        boolean isCandidate = isCandidateOwner(application, actorEmail);
        if (!isCandidate) {
            applicationRecruiterAuthorization.authorizeApplication(application, actorEmail, "VIEW_APPLICATION");
        }

        return commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId)
                .stream()
                .map(ResponseCommitmentDto::fromEntity)
                .collect(Collectors.toList());
    }

    private boolean isCandidateOwner(JobApplication application, String email) {
        if (email == null) return false;
        if (application.getUser() != null && email.equalsIgnoreCase(application.getUser().getEmail())) {
            return true;
        }
        if (application.getCandidateEmailSnapshot() != null && email.equalsIgnoreCase(application.getCandidateEmailSnapshot())) {
            return true;
        }
        return false;
    }

    private String resolveStatusTitle(ApplicationStatus status) {
        switch (status) {
            case APPLIED:
                return "Application Submitted & Received";
            case SCREENING:
                return "Under Active Qualification Review";
            case SHORTLISTED:
                return "Shortlisted for Next Steps";
            case INTERVIEW:
                return "Interview Loop in Progress";
            case OFFER:
                return "Official Employment Offer Extended";
            case HIRED:
                return "Offer Finalized & Hired";
            case REJECTED:
                return "Application Process Concluded";
            case WITHDRAWN:
                return "Voluntarily Withdrawn by Candidate";
            default:
                return "Application Under Review";
        }
    }

    private String resolveStatusExplanation(ApplicationStatus status) {
        switch (status) {
            case APPLIED:
                return "Your application materials and screening questionnaire have been successfully logged and queued for review.";
            case SCREENING:
                return "The recruiting and talent team is reviewing your resume, experience, and submission answers against role prerequisites.";
            case SHORTLISTED:
                return "Congratulations! Your profile has passed initial screening requirements and advanced to the interview scheduling pool.";
            case INTERVIEW:
                return "You have advanced to active interview rounds. Complete your scheduled discussions and evaluations with the panel.";
            case OFFER:
                return "Congratulations! An official job offer package has been extended. Review the compensation breakdown, equity, and benefits.";
            case HIRED:
                return "Hiring confirmation complete! You have been successfully hired for this position. Welcome to the team!";
            case REJECTED:
                return "The hiring organization has concluded reviews and selected other candidates whose experience more closely matches current needs.";
            case WITHDRAWN:
                return "You have voluntarily withdrawn this application from consideration. No further recruitment actions are active.";
            default:
                return "Your application is currently being processed by the talent acquisition team.";
        }
    }

    private String resolveExpectedNextStep(ApplicationStatus status) {
        switch (status) {
            case APPLIED:
                return "A recruiter will evaluate your profile against job requirements.";
            case SCREENING:
                return "Screening feedback will determine if you advance to interview loops.";
            case SHORTLISTED:
                return "The recruitment coordinator will reach out with interview scheduling options.";
            case INTERVIEW:
                return "Attend scheduled rounds; interviewer feedback will be compiled following all sessions.";
            case OFFER:
                return "Accept, negotiate, or decline your offer package before the response deadline.";
            case HIRED:
                return "The HR onboarding team will follow up with pre-hire documentation and start dates.";
            case REJECTED:
                return "No further action needed. You may continue exploring other open roles.";
            case WITHDRAWN:
                return "This application is closed. You may apply for future openings at any time.";
            default:
                return "Next updates will appear here as the hiring team progresses your profile.";
        }
    }

    private List<CandidateTimelineEventDto> buildCandidateTimeline(
            JobApplication application, List<ApplicationResponseCommitment> commitments) {

        List<CandidateTimelineEventDto> events = new ArrayList<>();

        // 1. Authoritative Submission Timestamp
        LocalDateTime submittedAt = application.getCreatedAt();
        if (submittedAt == null && application.getAppliedDate() != null) {
            submittedAt = application.getAppliedDate().atStartOfDay();
        }

        // 2. Load Status Histories (authoritative DB query first, fallback to in-memory)
        List<ApplicationStatusHistory> histories = null;
        ApplicationStatusHistoryRepository historyRepo =
                statusHistoryRepositoryProvider != null ? statusHistoryRepositoryProvider.getIfAvailable() : null;
        if (historyRepo != null) {
            try {
                histories = historyRepo.findByApplicationIdOrderByChangedAtAsc(application.getId());
            } catch (Exception ex) {
                log.debug("Could not query statusHistoryRepository for application {}: {}", application.getId(), ex.getMessage());
            }
        }
        if (histories == null || histories.isEmpty()) {
            histories = application.getStatusHistory() != null ? application.getStatusHistory() : Collections.emptyList();
        }

        // Check if status history contains the original submission row
        ApplicationStatusHistory initialSubmissionHistory = null;
        for (ApplicationStatusHistory h : histories) {
            if (h.getNewStatus() == ApplicationStatus.APPLIED && (h.getPreviousStatus() == null || h.getPreviousStatus() == ApplicationStatus.APPLIED)) {
                initialSubmissionHistory = h;
                break;
            }
        }
        if (initialSubmissionHistory != null && initialSubmissionHistory.getChangedAt() != null) {
            submittedAt = initialSubmissionHistory.getChangedAt();
        }
        if (submittedAt == null) {
            submittedAt = LocalDateTime.now();
        }

        boolean isCurrentApplied = application.getStatus() == ApplicationStatus.APPLIED;
        events.add(CandidateTimelineEventDto.builder()
                .eventId("APP_SUBMITTED_" + application.getId())
                .applicationId(application.getId())
                .timestamp(submittedAt)
                .eventType(CandidateTimelineEventType.APPLICATION_SUBMITTED)
                .title("Application Submitted")
                .description("Application successfully submitted and entered recruitment queue.")
                .badgeType("primary")
                .previousStatus(null)
                .newStatus(ApplicationStatus.APPLIED.name())
                .actorRole("CANDIDATE")
                .isCurrentState(isCurrentApplied)
                .deduplicationKey("SUBMISSION_" + application.getId())
                .build());

        // 3. Status Progression Events (with de-duplication)
        ApplicationStatus previousStatusSeen = ApplicationStatus.APPLIED;

        for (ApplicationStatusHistory history : histories) {
            ApplicationStatus newSt = history.getNewStatus();
            ApplicationStatus prevSt = history.getPreviousStatus();

            // Skip initial submission row if already represented
            if (newSt == ApplicationStatus.APPLIED && (prevSt == null || prevSt == ApplicationStatus.APPLIED)) {
                continue;
            }

            // Skip no-op transitions (e.g. SCREENING -> SCREENING)
            if (newSt == prevSt || newSt == previousStatusSeen) {
                continue;
            }

            LocalDateTime changeTime = history.getChangedAt() != null ? history.getChangedAt() : submittedAt;
            if (changeTime.isBefore(submittedAt)) {
                changeTime = submittedAt.plusSeconds(1);
            }

            CandidateTimelineEventType eventType = mapStatusToEventType(newSt);
            String title = mapStatusToEventTitle(newSt);
            String desc = mapStatusToEventDescription(newSt, history.getReason());
            boolean isCurrent = (newSt == application.getStatus());

            events.add(CandidateTimelineEventDto.builder()
                    .eventId("STATUS_" + history.getId())
                    .applicationId(application.getId())
                    .timestamp(changeTime)
                    .eventType(eventType)
                    .title(title)
                    .description(desc)
                    .badgeType(mapStatusToBadge(newSt))
                    .previousStatus(prevSt != null ? prevSt.name() : previousStatusSeen.name())
                    .newStatus(newSt.name())
                    .actorRole(history.getActorRole() != null ? history.getActorRole() : "RECRUITER")
                    .isCurrentState(isCurrent)
                    .deduplicationKey("STATUS_" + history.getId())
                    .build());

            previousStatusSeen = newSt;
        }

        // 4. Incomplete / Legacy Historical Record Fallback
        if (application.getStatus() != null && application.getStatus() != ApplicationStatus.APPLIED && previousStatusSeen != application.getStatus()) {
            LocalDateTime stateTime = application.getUpdatedAt() != null ? application.getUpdatedAt() : submittedAt.plusMinutes(1);
            ApplicationStatus cur = application.getStatus();
            events.add(CandidateTimelineEventDto.builder()
                    .eventId("INFERRED_STATUS_" + application.getId())
                    .applicationId(application.getId())
                    .timestamp(stateTime)
                    .eventType(mapStatusToEventType(cur))
                    .title("Current Stage: " + mapStatusToEventTitle(cur))
                    .description("Application active in " + cur.name() + " stage. (Migrated historical record).")
                    .badgeType(mapStatusToBadge(cur))
                    .previousStatus(previousStatusSeen != null ? previousStatusSeen.name() : ApplicationStatus.APPLIED.name())
                    .newStatus(cur.name())
                    .actorRole("SYSTEM")
                    .isCurrentState(true)
                    .deduplicationKey("INFERRED_" + application.getId())
                    .build());
        }

        // 5. Commitments
        for (ApplicationResponseCommitment commit : commitments) {
            if (commit.getCreatedAt() != null) {
                events.add(CandidateTimelineEventDto.builder()
                        .eventId("COMMIT_CREATED_" + commit.getId())
                        .applicationId(application.getId())
                        .timestamp(commit.getCreatedAt())
                        .eventType(CandidateTimelineEventType.COMMITMENT_SET)
                        .title("Response Commitment: " + commit.getCommitmentType().getDisplayName())
                        .description(commit.getCandidateExplanation())
                        .badgeType("neutral")
                        .actorRole("RECRUITER")
                        .deduplicationKey("COMMIT_CREATED_" + commit.getId())
                        .build());
            }
            if (commit.getStatus() == CommitmentStatus.MET && commit.getMetAt() != null) {
                events.add(CandidateTimelineEventDto.builder()
                        .eventId("COMMIT_MET_" + commit.getId())
                        .applicationId(application.getId())
                        .timestamp(commit.getMetAt())
                        .eventType(CandidateTimelineEventType.COMMITMENT_MET)
                        .title("Commitment Fulfilled: " + commit.getCommitmentType().getDisplayName())
                        .description("Employer met response commitment milestone.")
                        .badgeType("success")
                        .actorRole("RECRUITER")
                        .deduplicationKey("COMMIT_MET_" + commit.getId())
                        .build());
            }
            if (commit.getStatus() == CommitmentStatus.REVISED && commit.getUpdatedAt() != null) {
                events.add(CandidateTimelineEventDto.builder()
                        .eventId("COMMIT_REVISED_" + commit.getId())
                        .applicationId(application.getId())
                        .timestamp(commit.getUpdatedAt())
                        .eventType(CandidateTimelineEventType.COMMITMENT_REVISED)
                        .title("Response Commitment Revised")
                        .description(commit.getRevisionReason() != null ? commit.getRevisionReason() : "Expected response timeline updated by employer.")
                        .badgeType("warning")
                        .actorRole("RECRUITER")
                        .deduplicationKey("COMMIT_REVISED_" + commit.getId())
                        .build());
            }
        }

        // 6. Interviews (Candidate-visible scheduling milestones)
        InterviewRepository interviewRepo = interviewRepositoryProvider != null ? interviewRepositoryProvider.getIfAvailable() : null;
        if (interviewRepo != null) {
            try {
                List<Interview> interviews = interviewRepo.findByApplicationIdOrderByScheduledAtAsc(application.getId());
                for (Interview interview : interviews) {
                    LocalDateTime scheduled = interview.getScheduledAt();
                    if (scheduled != null) {
                        events.add(CandidateTimelineEventDto.builder()
                                .eventId("INTERVIEW_" + interview.getId())
                                .applicationId(application.getId())
                                .timestamp(scheduled)
                                .eventType(CandidateTimelineEventType.INTERVIEW_SCHEDULED)
                                .title("Interview Round: " + (interview.getInterviewTitle() != null ? interview.getInterviewTitle() : "Interview Scheduled"))
                                .description("Type: " + (interview.getInterviewType() != null ? interview.getInterviewType().name() : "Standard") + " (" + interview.getStatus() + ")")
                                .badgeType("primary")
                                .actorRole("RECRUITER")
                                .deduplicationKey("INTERVIEW_" + interview.getId())
                                .build());
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not attach interviews to timeline for application #{}", application.getId(), ex);
            }
        }

        // 7. Job Offer Event (if extended)
        JobOfferRepository offerRepo = jobOfferRepositoryProvider != null ? jobOfferRepositoryProvider.getIfAvailable() : null;
        if (offerRepo != null) {
            try {
                Optional<JobOffer> offerOpt = offerRepo.findByApplicationId(application.getId());
                if (offerOpt.isPresent()) {
                    JobOffer offer = offerOpt.get();
                    if (offer.getCreatedAt() != null) {
                        events.add(CandidateTimelineEventDto.builder()
                                .eventId("OFFER_" + offer.getId())
                                .applicationId(application.getId())
                                .timestamp(offer.getCreatedAt())
                                .eventType(CandidateTimelineEventType.OFFER_DELIVERED)
                                .title("Formal Job Offer Package Extended")
                                .description("Official offer package generated with compensation details.")
                                .badgeType("success")
                                .actorRole("RECRUITER")
                                .deduplicationKey("OFFER_" + offer.getId())
                                .build());
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not attach offer to timeline for application #{}", application.getId(), ex);
            }
        }

        // STRICT PRIVACY GUARANTEE: Never include CandidateEvaluation, reviewer scores, or internal notes!

        // 8. Deterministic Chronological Sorting with Category Tie-Breaking
        events.sort((a, b) -> {
            int timeCmp = a.getTimestamp().compareTo(b.getTimestamp());
            if (timeCmp != 0) return timeCmp;
            int prioA = getEventPriority(a.getEventType());
            int prioB = getEventPriority(b.getEventType());
            if (prioA != prioB) return Integer.compare(prioA, prioB);
            return a.getEventId().compareTo(b.getEventId());
        });

        return events;
    }

    private int getEventPriority(CandidateTimelineEventType type) {
        if (type == null) return 99;
        switch (type) {
            case APPLICATION_SUBMITTED: return 1;
            case SCREENING_STARTED: return 2;
            case SHORTLISTED: return 3;
            case COMMITMENT_SET:
            case COMMITMENT_REVISED:
            case COMMITMENT_MET: return 4;
            case INTERVIEW_SCHEDULED:
            case INTERVIEW_COMPLETED: return 5;
            case OFFER_PREPARED:
            case OFFER_DELIVERED: return 6;
            case APPLICATION_HIRED:
            case APPLICATION_REJECTED:
            case APPLICATION_WITHDRAWN: return 7;
            default: return 8;
        }
    }

    private CandidateTimelineEventType mapStatusToEventType(ApplicationStatus status) {
        if (status == null) return CandidateTimelineEventType.APPLICATION_SUBMITTED;
        switch (status) {
            case SCREENING: return CandidateTimelineEventType.SCREENING_STARTED;
            case SHORTLISTED: return CandidateTimelineEventType.SHORTLISTED;
            case INTERVIEW: return CandidateTimelineEventType.INTERVIEW_SCHEDULED;
            case OFFER: return CandidateTimelineEventType.OFFER_DELIVERED;
            case HIRED: return CandidateTimelineEventType.APPLICATION_HIRED;
            case REJECTED: return CandidateTimelineEventType.APPLICATION_REJECTED;
            case WITHDRAWN: return CandidateTimelineEventType.APPLICATION_WITHDRAWN;
            default: return CandidateTimelineEventType.APPLICATION_SUBMITTED;
        }
    }

    private String mapStatusToEventTitle(ApplicationStatus status) {
        if (status == null) return "Status Update";
        switch (status) {
            case SCREENING: return "Qualification Screening Commenced";
            case SHORTLISTED: return "Application Shortlisted";
            case INTERVIEW: return "Interview Loop Activated";
            case OFFER: return "Job Offer Prepared";
            case HIRED: return "Candidate Hired";
            case REJECTED: return "Review Concluded";
            case WITHDRAWN: return "Application Voluntarily Withdrawn";
            default: return "Status Updated to " + status.name();
        }
    }

    private String mapStatusToEventDescription(ApplicationStatus status, String customReason) {
        if (status == null) return "Application state progressed.";
        if (customReason != null && !customReason.isBlank() && !customReason.startsWith("Transitioned from") && !customReason.contains("| Note:")) {
            return customReason.trim();
        }
        switch (status) {
            case SCREENING: return "Application moved to active candidate screening.";
            case SHORTLISTED: return "Candidate profile selected for interview rounds.";
            case INTERVIEW: return "Interview panel coordination commenced.";
            case OFFER: return "Candidate selected for employment offer.";
            case HIRED: return "Offer accepted and hiring finalized.";
            case REJECTED: return "Hiring team concluded review of this application.";
            case WITHDRAWN: return "Application withdrawn by candidate.";
            default: return "Application status updated to " + status.name();
        }
    }

    private String mapStatusToBadge(ApplicationStatus status) {
        if (status == null) return "neutral";
        switch (status) {
            case OFFER:
            case HIRED: return "success";
            case REJECTED: return "danger";
            case WITHDRAWN: return "warning";
            case SHORTLISTED:
            case INTERVIEW: return "primary";
            case SCREENING: return "info";
            default: return "neutral";
        }
    }

    private Map<String, Object> parseFormAnswers(String json) {
        if (json == null || json.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ex) {
            log.warn("Could not parse formAnswersJson: {}", json, ex);
            return Collections.emptyMap();
        }
    }

    // ─── MODULE 40: NEXT STEPS & DEADLINE RESOLUTION ───

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationNextStepDto> getNextSteps(Long applicationId, String actorEmail) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        boolean isCandidate = isCandidateOwner(application, actorEmail);
        if (!isCandidate) {
            try {
                applicationRecruiterAuthorization.authorizeApplication(application, actorEmail, "VIEW_APPLICATION");
            } catch (Exception ex) {
                log.warn("Access denied for actor {} to application next-steps #{}", actorEmail, applicationId);
                throw new AccessDeniedException("You are not authorized to view this application");
            }
        }

        List<ApplicationResponseCommitment> allCommitments =
                commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId);
        ApplicationStatus status = application.getStatus() != null ? application.getStatus() : ApplicationStatus.APPLIED;
        return resolveNextSteps(application, allCommitments, status);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationDeadlineDto> getDeadlines(Long applicationId, String actorEmail) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        boolean isCandidate = isCandidateOwner(application, actorEmail);
        if (!isCandidate) {
            try {
                applicationRecruiterAuthorization.authorizeApplication(application, actorEmail, "VIEW_APPLICATION");
            } catch (Exception ex) {
                log.warn("Access denied for actor {} to application deadlines #{}", actorEmail, applicationId);
                throw new AccessDeniedException("You are not authorized to view this application");
            }
        }

        List<ApplicationResponseCommitment> allCommitments =
                commitmentRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId);
        ApplicationStatus status = application.getStatus() != null ? application.getStatus() : ApplicationStatus.APPLIED;
        return resolveDeadlines(application, allCommitments, status);
    }

    private List<ApplicationNextStepDto> resolveNextSteps(
            JobApplication application, List<ApplicationResponseCommitment> commitments, ApplicationStatus status) {

        List<ApplicationNextStepDto> steps = new ArrayList<>();
        ApplicationResponseCommitment activeCommit = commitments != null ? commitments.stream()
                .filter(c -> c.getStatus() == CommitmentStatus.UPCOMING || c.getStatus() == CommitmentStatus.REVISED)
                .findFirst().orElse(null) : null;

        Long jobId = application.getJobId();
        String jobUrl = jobId != null ? "/app/user/job-detail/job-detail.html?id=" + jobId : null;

        switch (status) {
            case APPLIED:
                steps.add(ApplicationNextStepDto.builder()
                        .id("STEP_QUALIFICATION_REVIEW")
                        .title("Recruiter Qualification Screening")
                        .description("Your application materials and questionnaire responses have entered the employer's review queue.")
                        .ownerType("EMPLOYER")
                        .obligationType("INFORMATIONAL")
                        .status("WAITING_ON_EMPLOYER")
                        .actionUrl(jobUrl)
                        .actionLabel("View Job Description")
                        .isCandidateActionRequired(false)
                        .isCompleted(false)
                        .build());
                steps.add(ApplicationNextStepDto.builder()
                        .id("STEP_SUBMISSION_VERIFICATION")
                        .title("Verify Application Details")
                        .description("Confirm attached resume and submitted contact information are up to date.")
                        .ownerType("CANDIDATE")
                        .obligationType("OPTIONAL")
                        .status("PENDING")
                        .isCandidateActionRequired(false)
                        .isCompleted(false)
                        .build());
                break;

            case SCREENING:
                steps.add(ApplicationNextStepDto.builder()
                        .id("STEP_ACTIVE_SCREENING")
                        .title("Recruitment Team Profile Evaluation")
                        .description("The talent team is actively reviewing your qualifications against role criteria.")
                        .ownerType("EMPLOYER")
                        .obligationType("INFORMATIONAL")
                        .status("WAITING_ON_EMPLOYER")
                        .isCandidateActionRequired(false)
                        .isCompleted(false)
                        .build());
                if (activeCommit != null) {
                    boolean isCommitOverdue = activeCommit.getExpectedResponseDate() != null
                            && activeCommit.getExpectedResponseDate().isBefore(LocalDateTime.now())
                            && activeCommit.getStatus() != CommitmentStatus.MET
                            && activeCommit.getStatus() != CommitmentStatus.CANCELLED;
                    steps.add(ApplicationNextStepDto.builder()
                            .id("STEP_COMMITMENT_SLA")
                            .title("Awaiting Recruiter Response SLA")
                            .description("Stated response commitment: " + activeCommit.getCommitmentType().getDisplayName() +
                                    (activeCommit.getExpectedResponseDate() != null ? " by " + activeCommit.getExpectedResponseDate() : ""))
                            .ownerType("EMPLOYER")
                            .obligationType("INFORMATIONAL")
                            .status(isCommitOverdue ? "EXPIRED" : "WAITING_ON_EMPLOYER")
                            .dueAt(activeCommit.getExpectedResponseDate())
                            .isCandidateActionRequired(false)
                            .isCompleted(false)
                            .build());
                }
                break;

            case SHORTLISTED:
                steps.add(ApplicationNextStepDto.builder()
                        .id("STEP_INTERVIEW_PREPARATION")
                        .title("Interview Coordination & Panel Setup")
                        .description("Your application has been shortlisted. The recruitment team is organizing panel availability.")
                        .ownerType("EMPLOYER")
                        .obligationType("INFORMATIONAL")
                        .status("WAITING_ON_EMPLOYER")
                        .isCandidateActionRequired(false)
                        .isCompleted(false)
                        .build());
                break;

            case INTERVIEW:
                List<Interview> upcomingInterviews = getUpcomingInterviews(application.getId());
                if (upcomingInterviews != null && !upcomingInterviews.isEmpty()) {
                    for (Interview interview : upcomingInterviews) {
                        String roundName = interview.getInterviewTitle() != null ? interview.getInterviewTitle() :
                                (interview.getRound() != null ? interview.getRound().name() : "Interview Session");
                        steps.add(ApplicationNextStepDto.builder()
                                .id("STEP_ATTEND_INTERVIEW_" + interview.getId())
                                .title("Attend " + roundName)
                                .description("Type: " + (interview.getInterviewType() != null ? interview.getInterviewType().name() : "General") +
                                        (interview.getScheduledAt() != null ? " on " + interview.getScheduledAt() : "") +
                                        ". Review key role competencies prior to the discussion.")
                                .ownerType("CANDIDATE")
                                .obligationType("MANDATORY")
                                .status("PENDING")
                                .actionUrl("/app/user/interviews/interviews.html")
                                .actionLabel("View Interview Details")
                                .dueAt(interview.getScheduledAt())
                                .isCandidateActionRequired(true)
                                .isCompleted(false)
                                .build());
                    }
                } else {
                    steps.add(ApplicationNextStepDto.builder()
                            .id("STEP_AWAIT_INTERVIEW_SCHEDULE")
                            .title("Awaiting Interview Session Coordination")
                            .description("Interview rounds are active for this application. You will receive session schedule details shortly.")
                            .ownerType("EMPLOYER")
                            .obligationType("INFORMATIONAL")
                            .status("WAITING_ON_EMPLOYER")
                            .actionUrl("/app/user/interviews/interviews.html")
                            .actionLabel("Open Interview Center")
                            .isCandidateActionRequired(false)
                            .isCompleted(false)
                            .build());
                }
                break;

            case OFFER:
                JobOffer activeOffer = getActiveJobOffer(application.getId());
                if (activeOffer != null && activeOffer.getStatus() == OfferStatus.ACCEPTED) {
                    steps.add(ApplicationNextStepDto.builder()
                            .id("STEP_OFFER_ACCEPTED")
                            .title("Offer Accepted — Pre-Hire Onboarding")
                            .description("Congratulations! You have accepted the formal job offer. HR will initiate orientation next steps.")
                            .ownerType("EMPLOYER")
                            .obligationType("INFORMATIONAL")
                            .status("COMPLETED")
                            .isCandidateActionRequired(false)
                            .isCompleted(true)
                            .build());
                } else if (activeOffer != null && (activeOffer.getStatus() == OfferStatus.EXTENDED || activeOffer.getStatus() == OfferStatus.DRAFT)) {
                    steps.add(ApplicationNextStepDto.builder()
                            .id("STEP_REVIEW_OFFER")
                            .title("Review & Respond to Official Job Offer Package")
                            .description("A formal offer package has been extended. Review compensation, equity, and benefits terms before expiration.")
                            .ownerType("CANDIDATE")
                            .obligationType("MANDATORY")
                            .status("PENDING")
                            .actionUrl(jobUrl)
                            .actionLabel("Review Offer Terms")
                            .dueAt(activeOffer.getExpirationDate())
                            .isCandidateActionRequired(true)
                            .isCompleted(false)
                            .build());
                } else {
                    steps.add(ApplicationNextStepDto.builder()
                            .id("STEP_OFFER_GENERATION")
                            .title("Offer Package Documentation Generation")
                            .description("The hiring team is finalizing your formal offer documentation and compensation package.")
                            .ownerType("EMPLOYER")
                            .obligationType("INFORMATIONAL")
                            .status("WAITING_ON_EMPLOYER")
                            .isCandidateActionRequired(false)
                            .isCompleted(false)
                            .build());
                }
                break;

            case HIRED:
                steps.add(ApplicationNextStepDto.builder()
                        .id("STEP_ONBOARDING_WELCOME")
                        .title("Pre-Employment Onboarding Kickoff")
                        .description("Hiring finalized. Talent operations and HR will deliver initial orientation steps and equipment logistics.")
                        .ownerType("EMPLOYER")
                        .obligationType("INFORMATIONAL")
                        .status("CLOSED")
                        .isCandidateActionRequired(false)
                        .isCompleted(true)
                        .build());
                break;

            case REJECTED:
                steps.add(ApplicationNextStepDto.builder()
                        .id("STEP_PROCESS_CONCLUDED")
                        .title("Application Review Concluded")
                        .description("The recruitment process for this role has ended. No further candidate actions are needed.")
                        .ownerType("EMPLOYER")
                        .obligationType("INFORMATIONAL")
                        .status("CLOSED")
                        .actionUrl("/app/user/jobs/jobs.html")
                        .actionLabel("Explore Other Open Roles")
                        .isCandidateActionRequired(false)
                        .isCompleted(true)
                        .build());
                break;

            case WITHDRAWN:
                steps.add(ApplicationNextStepDto.builder()
                        .id("STEP_WITHDRAWN_CLOSED")
                        .title("Application Voluntarily Withdrawn")
                        .description("You have withdrawn this application. Consider exploring other current vacancies.")
                        .ownerType("CANDIDATE")
                        .obligationType("INFORMATIONAL")
                        .status("CLOSED")
                        .actionUrl("/app/user/jobs/jobs.html")
                        .actionLabel("Browse Job Openings")
                        .isCandidateActionRequired(false)
                        .isCompleted(true)
                        .build());
                break;

            default:
                steps.add(ApplicationNextStepDto.builder()
                        .id("STEP_GENERAL_REVIEW")
                        .title("Application In Pipeline")
                        .description("Your application is being processed by the talent team.")
                        .ownerType("EMPLOYER")
                        .obligationType("INFORMATIONAL")
                        .status("WAITING_ON_EMPLOYER")
                        .isCandidateActionRequired(false)
                        .isCompleted(false)
                        .build());
                break;
        }

        return steps;
    }

    private List<ApplicationDeadlineDto> resolveDeadlines(
            JobApplication application, List<ApplicationResponseCommitment> commitments, ApplicationStatus status) {

        List<ApplicationDeadlineDto> deadlines = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        // 1. Recruiter Response Commitments
        if (commitments != null) {
            for (ApplicationResponseCommitment commit : commitments) {
                if (commit.getExpectedResponseDate() != null) {
                    String dStatus = computeDeadlineStatus(commit.getExpectedResponseDate(), commit.getStatus());
                    Long remainingHours = computeRemainingHours(commit.getExpectedResponseDate(), now);
                    Long remainingDays = computeRemainingDays(commit.getExpectedResponseDate(), now);

                    deadlines.add(ApplicationDeadlineDto.builder()
                            .deadlineId("COMMIT_" + commit.getId())
                            .deadlineType("RECRUITER_RESPONSE_SLA")
                            .deadlineTypeDisplayName("Recruiter Response SLA: " + commit.getCommitmentType().getDisplayName())
                            .deadlineDate(commit.getExpectedResponseDate())
                            .timezone("UTC")
                            .status(dStatus)
                            .isConfirmed(true)
                            .provenance("EMPLOYER_SLA")
                            .sourceDescription(commit.getCandidateExplanation() != null ? commit.getCandidateExplanation() : "Employer stated response window")
                            .remainingHours(remainingHours)
                            .remainingDays(remainingDays)
                            .build());
                }
            }
        }

        // 2. Scheduled Interviews
        List<Interview> interviews = getUpcomingInterviews(application.getId());
        if (interviews != null) {
            for (Interview interview : interviews) {
                if (interview.getScheduledAt() != null) {
                    String dStatus = computeDeadlineStatus(interview.getScheduledAt(),
                            interview.getStatus() == InterviewStatus.COMPLETED ? CommitmentStatus.MET :
                            interview.getStatus() == InterviewStatus.CANCELLED ? CommitmentStatus.CANCELLED : null);
                    Long remainingHours = computeRemainingHours(interview.getScheduledAt(), now);
                    Long remainingDays = computeRemainingDays(interview.getScheduledAt(), now);

                    deadlines.add(ApplicationDeadlineDto.builder()
                            .deadlineId("INTERVIEW_" + interview.getId())
                            .deadlineType("INTERVIEW_SCHEDULED")
                            .deadlineTypeDisplayName("Interview Session: " + (interview.getInterviewTitle() != null ? interview.getInterviewTitle() : (interview.getRound() != null ? interview.getRound().name() : "Round")))
                            .deadlineDate(interview.getScheduledAt())
                            .timezone(interview.getTimezone() != null ? interview.getTimezone() : "UTC")
                            .status(dStatus)
                            .isConfirmed(true)
                            .provenance("CONFIRMED_FACT")
                            .sourceDescription("Scheduled evaluation round (" + (interview.getInterviewType() != null ? interview.getInterviewType().name() : "Standard") + ")")
                            .remainingHours(remainingHours)
                            .remainingDays(remainingDays)
                            .associatedActionUrl("/app/user/interviews/interviews.html")
                            .associatedActionLabel("Interview Center")
                            .build());
                }
            }
        }

        // 3. Job Offer Expiration
        JobOffer offer = getActiveJobOffer(application.getId());
        if (offer != null && offer.getExpirationDate() != null) {
            CommitmentStatus cStatus = null;
            if (offer.getStatus() == OfferStatus.ACCEPTED) cStatus = CommitmentStatus.MET;
            else if (offer.getStatus() == OfferStatus.WITHDRAWN || offer.getStatus() == OfferStatus.REJECTED) cStatus = CommitmentStatus.CANCELLED;

            String dStatus = computeDeadlineStatus(offer.getExpirationDate(), cStatus);
            Long remainingHours = computeRemainingHours(offer.getExpirationDate(), now);
            Long remainingDays = computeRemainingDays(offer.getExpirationDate(), now);

            deadlines.add(ApplicationDeadlineDto.builder()
                    .deadlineId("OFFER_" + offer.getId())
                    .deadlineType("OFFER_EXPIRATION")
                    .deadlineTypeDisplayName("Job Offer Decision Deadline")
                    .deadlineDate(offer.getExpirationDate())
                    .timezone("UTC")
                    .status(dStatus)
                    .isConfirmed(true)
                    .provenance("CONFIRMED_FACT")
                    .sourceDescription("Formal expiration date for extended employment offer")
                    .remainingHours(remainingHours)
                    .remainingDays(remainingDays)
                    .associatedActionUrl(application.getJobId() != null ? "/app/user/job-detail/job-detail.html?id=" + application.getJobId() : null)
                    .associatedActionLabel("Review Offer Terms")
                    .build());
        }

        // 4. Follow-up task due at
        if (application.getNextActionDueAt() != null) {
            String dStatus = computeDeadlineStatus(application.getNextActionDueAt(), null);
            Long remainingHours = computeRemainingHours(application.getNextActionDueAt(), now);
            Long remainingDays = computeRemainingDays(application.getNextActionDueAt(), now);

            deadlines.add(ApplicationDeadlineDto.builder()
                    .deadlineId("TASK_DUE_" + application.getId())
                    .deadlineType("CANDIDATE_ACTION")
                    .deadlineTypeDisplayName("Application Action Due Date")
                    .deadlineDate(application.getNextActionDueAt())
                    .timezone("UTC")
                    .status(dStatus)
                    .isConfirmed(true)
                    .provenance("CONFIRMED_FACT")
                    .sourceDescription("Milestone action target deadline for this application")
                    .remainingHours(remainingHours)
                    .remainingDays(remainingDays)
                    .build());
        }

        // If no confirmed deadlines exist at all, return an explicit UNAVAILABLE record
        // (Do NOT fabricate fake deadlines!)
        if (deadlines.isEmpty()) {
            deadlines.add(ApplicationDeadlineDto.builder()
                    .deadlineId("NO_CONFIRMED_DEADLINE")
                    .deadlineType("UNAVAILABLE")
                    .deadlineTypeDisplayName("No Confirmed Deadlines")
                    .deadlineDate(null)
                    .timezone("UTC")
                    .status("UNAVAILABLE")
                    .isConfirmed(false)
                    .provenance("NOT_AVAILABLE")
                    .sourceDescription("No confirmed response or decision deadlines have been scheduled by the hiring team for this stage.")
                    .remainingHours(null)
                    .remainingDays(null)
                    .build());
        }

        return deadlines;
    }

    private String computeDeadlineStatus(LocalDateTime date, CommitmentStatus commitStatus) {
        if (commitStatus == CommitmentStatus.MET) return "COMPLETED";
        if (commitStatus == CommitmentStatus.CANCELLED) return "CANCELLED";
        if (commitStatus == CommitmentStatus.REVISED) return "EXTENDED";
        if (date == null) return "UNAVAILABLE";

        LocalDateTime now = LocalDateTime.now();
        if (date.isBefore(now)) return "PASSED";
        if (date.isBefore(now.plusHours(6))) return "DUE";
        if (date.isBefore(now.plusHours(24))) return "APPROACHING";
        return "UPCOMING";
    }

    private Long computeRemainingHours(LocalDateTime target, LocalDateTime now) {
        if (target == null || now == null) return null;
        return Duration.between(now, target).toHours();
    }

    private Long computeRemainingDays(LocalDateTime target, LocalDateTime now) {
        if (target == null || now == null) return null;
        return Duration.between(now, target).toDays();
    }

    private List<Interview> getUpcomingInterviews(Long applicationId) {
        if (interviewRepositoryProvider == null || interviewRepositoryProvider.getIfAvailable() == null) {
            return Collections.emptyList();
        }
        try {
            return interviewRepositoryProvider.getIfAvailable().findByApplicationIdOrderByScheduledAtAsc(applicationId);
        } catch (Exception ex) {
            log.debug("Could not query interviews for application #{}: {}", applicationId, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private JobOffer getActiveJobOffer(Long applicationId) {
        if (jobOfferRepositoryProvider == null || jobOfferRepositoryProvider.getIfAvailable() == null) {
            return null;
        }
        try {
            return jobOfferRepositoryProvider.getIfAvailable().findByApplicationId(applicationId).orElse(null);
        } catch (Exception ex) {
            log.debug("Could not query job offer for application #{}: {}", applicationId, ex.getMessage());
            return null;
        }
    }

    private JobResponsivenessSignalDto resolveHistoricalResponsiveness(Long jobId) {
        if (jobId == null || responsivenessSignalServiceProvider == null || responsivenessSignalServiceProvider.getIfAvailable() == null) {
            return null;
        }
        try {
            return responsivenessSignalServiceProvider.getIfAvailable().resolveJobResponsivenessSignal(jobId);
        } catch (Exception ex) {
            log.debug("Could not compute historical responsiveness signal for jobId {}: {}", jobId, ex.getMessage());
            return null;
        }
    }

    private List<DataProvenanceIndicatorDto> resolveProvenanceIndicators(
            ApplicationStatus status,
            ResponseCommitmentDto activeCommitment,
            boolean hasConfirmedDeadlines,
            JobResponsivenessSignalDto historicalResponsiveness) {

        List<DataProvenanceIndicatorDto> indicators = new ArrayList<>();

        indicators.add(DataProvenanceIndicatorDto.builder()
                .fieldKey("canonicalStatus")
                .label("Application Pipeline Status")
                .provenanceType("CONFIRMED_FACT")
                .explanation("Authoritative state confirmed directly in hiring organization database (" + status.name() + ").")
                .build());

        indicators.add(DataProvenanceIndicatorDto.builder()
                .fieldKey("activeCommitment")
                .label("Recruiter Response Commitment")
                .provenanceType(activeCommitment != null ? "EMPLOYER_SLA" : "NOT_AVAILABLE")
                .explanation(activeCommitment != null
                        ? "Recruiter-stated response commitment target window for this application."
                        : "No specific response commitment declared by the employer for this stage.")
                .build());

        indicators.add(DataProvenanceIndicatorDto.builder()
                .fieldKey("deadlines")
                .label("Deadlines & Scheduled Events")
                .provenanceType(hasConfirmedDeadlines ? "CONFIRMED_FACT" : "NOT_AVAILABLE")
                .explanation(hasConfirmedDeadlines
                        ? "Confirmed scheduling and decision milestones derived from verified events."
                        : "No confirmed schedule deadlines are currently active.")
                .build());

        boolean hasHistorical = historicalResponsiveness != null
                && Boolean.TRUE.equals(historicalResponsiveness.getHasHistoricalEvidence())
                && historicalResponsiveness.getHistoricalEvidence() != null;
        indicators.add(DataProvenanceIndicatorDto.builder()
                .fieldKey("historicalResponsiveness")
                .label("Historical Recruiter Responsiveness")
                .provenanceType(hasHistorical ? "HISTORICAL_AGGREGATE" : "NOT_AVAILABLE")
                .explanation(hasHistorical
                        ? "Aggregated past employer responsiveness metrics (observed median days, response rate)."
                        : "Insufficient historical responsiveness data available.")
                .build());

        return indicators;
    }
}
