package com.hyrrapp.modules.application.transparency.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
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
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ApplicationTransparencyServiceImpl implements ApplicationTransparencyService {

    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationResponseCommitmentRepository commitmentRepository;
    private final ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private final UserRepository userRepository;
    private final ObjectProvider<InterviewRepository> interviewRepositoryProvider;
    private final ObjectProvider<JobOfferRepository> jobOfferRepositoryProvider;
    private final ObjectMapper objectMapper;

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
                .formattedSalary(application.getSalary() != null ? "$" + application.getSalary().stripTrailingZeros().toPlainString() : null)
                .resumeDocumentId(application.getResumeDocumentId())
                .formAnswers(formAnswers)
                .isTerminal(status.isTerminal())
                .build();
    }

    @Override
    @Transactional
    public ResponseCommitmentDto createCommitment(Long applicationId, CreateResponseCommitmentRequest request, String actorEmail) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        Long companyId = applicationRecruiterAuthorization.authorizeApplication(application, actorEmail, "MANAGE_COMMITMENTS");
        User actor = userRepository.findByEmail(actorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", actorEmail));

        if (request.getExpectedResponseDate() == null) {
            throw new BadRequestException("Expected response date is required");
        }

        // If there's an existing upcoming commitment, mark it revised
        List<ApplicationResponseCommitment> existingUpcoming = commitmentRepository
                .findByApplicationIdOrderByCreatedAtDesc(applicationId)
                .stream()
                .filter(c -> c.getStatus() == CommitmentStatus.UPCOMING)
                .toList();

        for (ApplicationResponseCommitment prev : existingUpcoming) {
            prev.setStatus(CommitmentStatus.REVISED);
            prev.setRevisionReason("Superseded by new commitment: " + request.getCommitmentType().getDisplayName());
            commitmentRepository.save(prev);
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

        // 1. Initial Submission Event
        LocalDateTime submittedAt = application.getCreatedAt() != null ? application.getCreatedAt() : LocalDateTime.now();
        events.add(CandidateTimelineEventDto.builder()
                .eventId("APP_SUBMITTED_" + application.getId())
                .timestamp(submittedAt)
                .eventType(CandidateTimelineEventType.APPLICATION_SUBMITTED)
                .title("Application Submitted")
                .description("Application successfully submitted and entered recruitment queue.")
                .badgeType("primary")
                .build());

        // 2. Status History Transitions
        if (application.getStatusHistory() != null) {
            for (ApplicationStatusHistory history : application.getStatusHistory()) {
                LocalDateTime changeTime = history.getChangedAt() != null ? history.getChangedAt() : submittedAt;
                ApplicationStatus newSt = history.getNewStatus();

                CandidateTimelineEventType eventType = mapStatusToEventType(newSt);
                String title = mapStatusToEventTitle(newSt);
                String desc = mapStatusToEventDescription(newSt);

                events.add(CandidateTimelineEventDto.builder()
                        .eventId("STATUS_" + history.getId())
                        .timestamp(changeTime)
                        .eventType(eventType)
                        .title(title)
                        .description(desc)
                        .badgeType(mapStatusToBadge(newSt))
                        .build());
            }
        }

        // 3. Commitments
        for (ApplicationResponseCommitment commit : commitments) {
            if (commit.getCreatedAt() != null) {
                events.add(CandidateTimelineEventDto.builder()
                        .eventId("COMMIT_CREATED_" + commit.getId())
                        .timestamp(commit.getCreatedAt())
                        .eventType(CandidateTimelineEventType.COMMITMENT_SET)
                        .title("Response Commitment: " + commit.getCommitmentType().getDisplayName())
                        .description(commit.getCandidateExplanation())
                        .badgeType("neutral")
                        .build());
            }
            if (commit.getStatus() == CommitmentStatus.MET && commit.getMetAt() != null) {
                events.add(CandidateTimelineEventDto.builder()
                        .eventId("COMMIT_MET_" + commit.getId())
                        .timestamp(commit.getMetAt())
                        .eventType(CandidateTimelineEventType.COMMITMENT_MET)
                        .title("Commitment Fulfilled: " + commit.getCommitmentType().getDisplayName())
                        .description("Employer met response commitment milestone.")
                        .badgeType("success")
                        .build());
            }
            if (commit.getStatus() == CommitmentStatus.REVISED && commit.getUpdatedAt() != null) {
                events.add(CandidateTimelineEventDto.builder()
                        .eventId("COMMIT_REVISED_" + commit.getId())
                        .timestamp(commit.getUpdatedAt())
                        .eventType(CandidateTimelineEventType.COMMITMENT_REVISED)
                        .title("Response Commitment Revised")
                        .description(commit.getRevisionReason() != null ? commit.getRevisionReason() : "Expected response timeline updated by employer.")
                        .badgeType("warning")
                        .build());
            }
        }

        // 4. Interviews (Candidate-visible scheduling milestones)
        InterviewRepository interviewRepo = interviewRepositoryProvider.getIfAvailable();
        if (interviewRepo != null) {
            try {
                List<Interview> interviews = interviewRepo.findByApplicationIdOrderByScheduledAtAsc(application.getId());
                for (Interview interview : interviews) {
                    LocalDateTime scheduled = interview.getScheduledAt();
                    if (scheduled != null) {
                        events.add(CandidateTimelineEventDto.builder()
                                .eventId("INTERVIEW_" + interview.getId())
                                .timestamp(scheduled)
                                .eventType(CandidateTimelineEventType.INTERVIEW_SCHEDULED)
                                .title("Interview Round: " + (interview.getInterviewTitle() != null ? interview.getInterviewTitle() : "Interview Scheduled"))
                                .description("Type: " + (interview.getInterviewType() != null ? interview.getInterviewType().name() : "Standard") + " (" + interview.getStatus() + ")")
                                .badgeType("primary")
                                .build());
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not attach interviews to timeline for application #{}", application.getId(), ex);
            }
        }

        // 5. Job Offer Event (if extended)
        JobOfferRepository offerRepo = jobOfferRepositoryProvider.getIfAvailable();
        if (offerRepo != null) {
            try {
                Optional<JobOffer> offerOpt = offerRepo.findByApplicationId(application.getId());
                if (offerOpt.isPresent()) {
                    JobOffer offer = offerOpt.get();
                    if (offer.getCreatedAt() != null) {
                        events.add(CandidateTimelineEventDto.builder()
                                .eventId("OFFER_" + offer.getId())
                                .timestamp(offer.getCreatedAt())
                                .eventType(CandidateTimelineEventType.OFFER_DELIVERED)
                                .title("Formal Job Offer Package Extended")
                                .description("Official offer package generated with compensation details.")
                                .badgeType("success")
                                .build());
                    }
                }
            } catch (Exception ex) {
                log.debug("Could not attach offer to timeline for application #{}", application.getId(), ex);
            }
        }

        // STRICT PRIVACY GUARANTEE: Never include CandidateEvaluation, reviewer scores, or internal notes!

        // Sort events chronologically ascending
        events.sort(Comparator.comparing(CandidateTimelineEventDto::getTimestamp));
        return events;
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

    private String mapStatusToEventDescription(ApplicationStatus status) {
        if (status == null) return "Application state progressed.";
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
            case WITHDRAWN: return "neutral";
            case SHORTLISTED:
            case INTERVIEW: return "primary";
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
}
