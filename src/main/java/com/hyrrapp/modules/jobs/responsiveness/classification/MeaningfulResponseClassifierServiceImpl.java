package com.hyrrapp.modules.jobs.responsiveness.classification;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.entity.RecruitmentCommunication;
import com.hyrrapp.modules.recruitment.enums.CommunicationSenderType;
import com.hyrrapp.modules.recruitment.repository.RecruitmentCommunicationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class MeaningfulResponseClassifierServiceImpl implements MeaningfulResponseClassifierService {

    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final ObjectProvider<RecruitmentCommunicationRepository> communicationRepositoryProvider;
    private final ObjectProvider<InterviewRepository> interviewRepositoryProvider;

    @Override
    public List<QualifyingResponseEvent> extractQualifyingResponses(JobApplication application, LocalDateTime submissionTime) {
        if (application == null || application.getId() == null || submissionTime == null) {
            return Collections.emptyList();
        }

        List<QualifyingResponseEvent> events = new ArrayList<>();

        // 1. Evaluate ApplicationStatusHistory records
        try {
            List<ApplicationStatusHistory> histories = statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(application.getId());
            for (ApplicationStatusHistory h : histories) {
                if (h.getNewStatus() == null || h.getNewStatus() == ApplicationStatus.APPLIED || h.getNewStatus() == ApplicationStatus.WITHDRAWN) {
                    continue;
                }
                // Exclude candidate self-transitions
                if (h.getActorRole() != null && "CANDIDATE".equalsIgnoreCase(h.getActorRole().trim())) {
                    continue;
                }
                LocalDateTime timestamp = h.getChangedAt();
                if (timestamp == null || timestamp.isBefore(submissionTime)) {
                    continue; // Discard invalid/pre-submission timestamps
                }

                MeaningfulResponseEventType type = (h.getNewStatus() == ApplicationStatus.OFFER || h.getNewStatus() == ApplicationStatus.HIRED || h.getNewStatus() == ApplicationStatus.REJECTED)
                        ? MeaningfulResponseEventType.DECISION_COMMUNICATION
                        : MeaningfulResponseEventType.STATUS_ADVANCEMENT;

                events.add(QualifyingResponseEvent.builder()
                        .eventId("STATUS_HIST_" + h.getId())
                        .applicationId(application.getId())
                        .eventType(type)
                        .eventTimestamp(timestamp)
                        .actorRole(h.getActorRole() != null ? h.getActorRole() : "RECRUITER")
                        .actorUserId(h.getChangedBy() != null ? h.getChangedBy().getId() : null)
                        .isCandidateFacing(true)
                        .sourceReference("application_status_history#" + h.getId())
                        .eventSummary("Application transitioned to " + h.getNewStatus().name())
                        .build());
            }
        } catch (Exception ex) {
            log.debug("Error classifying status history for application {}: {}", application.getId(), ex.getMessage());
        }

        // 2. Evaluate RecruitmentCommunication records
        RecruitmentCommunicationRepository commRepo = communicationRepositoryProvider.getIfAvailable();
        if (commRepo != null) {
            try {
                List<RecruitmentCommunication> communications = commRepo.findByApplicationIdOrderByCreatedAtAsc(application.getId());
                for (RecruitmentCommunication c : communications) {
                    // Must be sent by recruiter/team and candidate-facing
                    if (c.getSenderType() != CommunicationSenderType.RECRUITER) {
                        continue; // Excludes SYSTEM, CANDIDATE, AUTOMATION
                    }
                    if (Boolean.FALSE.equals(c.getIsCandidateFacing()) || Boolean.TRUE.equals(c.getIsConfidential())) {
                        continue; // Excludes internal/confidential notes
                    }
                    LocalDateTime timestamp = c.getCreatedAt();
                    if (timestamp == null || timestamp.isBefore(submissionTime)) {
                        continue;
                    }

                    events.add(QualifyingResponseEvent.builder()
                            .eventId("COMM_" + c.getId())
                            .applicationId(application.getId())
                            .eventType(MeaningfulResponseEventType.DIRECT_COMMUNICATION)
                            .eventTimestamp(timestamp)
                            .actorRole("RECRUITER")
                            .actorUserId(c.getSenderUserId())
                            .isCandidateFacing(true)
                            .sourceReference("recruitment_communications#" + c.getId())
                            .eventSummary("Recruiter direct communication sent")
                            .build());
                }
            } catch (Exception ex) {
                log.debug("Error classifying communications for application {}: {}", application.getId(), ex.getMessage());
            }
        }

        // 3. Evaluate Interview scheduling events
        InterviewRepository intRepo = interviewRepositoryProvider.getIfAvailable();
        if (intRepo != null) {
            try {
                List<Interview> interviews = intRepo.findByApplicationIdOrderByScheduledAtAsc(application.getId());
                for (Interview i : interviews) {
                    LocalDateTime timestamp = i.getCreatedAt() != null ? i.getCreatedAt() : i.getScheduledAt();
                    if (timestamp == null || timestamp.isBefore(submissionTime)) {
                        continue;
                    }

                    events.add(QualifyingResponseEvent.builder()
                            .eventId("INT_" + i.getId())
                            .applicationId(application.getId())
                            .eventType(MeaningfulResponseEventType.INTERVIEW_INVITATION)
                            .eventTimestamp(timestamp)
                            .actorRole("RECRUITER")
                            .actorUserId(i.getInterviewer() != null ? i.getInterviewer().getId() : null)
                            .isCandidateFacing(true)
                            .sourceReference("interviews#" + i.getId())
                            .eventSummary("Interview invitation: " + (i.getInterviewTitle() != null ? i.getInterviewTitle() : "Interview Scheduled"))
                            .build());
                }
            } catch (Exception ex) {
                log.debug("Error classifying interviews for application {}: {}", application.getId(), ex.getMessage());
            }
        }

        // Sort chronologically ascending
        events.sort(Comparator.comparing(QualifyingResponseEvent::getEventTimestamp));
        return events;
    }

    @Override
    public Optional<QualifyingResponseEvent> findFirstMeaningfulResponse(JobApplication application, LocalDateTime submissionTime) {
        List<QualifyingResponseEvent> events = extractQualifyingResponses(application, submissionTime);
        return events.isEmpty() ? Optional.empty() : Optional.of(events.get(0));
    }

    @Override
    public boolean hasMeaningfulResponse(JobApplication application, LocalDateTime submissionTime) {
        return findFirstMeaningfulResponse(application, submissionTime).isPresent();
    }
}
