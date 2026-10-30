package com.hyrrapp.modules.recruitment.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

/**
 * Consumer for projecting recruitment lifecycle events onto Candidate Job Applications (Module 30).
 *
 * Consumer Name: hyrrapp-recruitment.application-lifecycle-projection
 *
 * Responsibilities:
 * - Listens to hiring decisions, offer lifecycle, and final confirmation events.
 * - Idempotently updates the target JobApplication status and audit history.
 * - Suppresses redundant transitions if the application is already in the target or terminal state.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentApplicationLifecycleProjectionConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "hyrrapp-recruitment.application-lifecycle-projection";

    private final JobApplicationRepository jobApplicationRepository;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        if (eventType == null) return false;
        return eventType == EventType.HIRING_DECISION_APPROVED
                || eventType == EventType.JOB_OFFER_GENERATED
                || eventType == EventType.JOB_OFFER_ACCEPTED
                || eventType == EventType.JOB_OFFER_REJECTED
                || eventType == EventType.FINAL_HIRING_CONFIRMED
                || eventType == EventType.APPLICATION_STATUS_CHANGED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("ApplicationLifecycleProjection: skipped empty envelope");
            return;
        }

        Long applicationId = extractApplicationId(envelope);
        if (applicationId == null) {
            log.warn("ApplicationLifecycleProjection: cannot resolve applicationId for event [{}]", envelope.getEventId());
            return;
        }

        Optional<JobApplication> appOpt = jobApplicationRepository.findById(applicationId);
        if (appOpt.isEmpty()) {
            log.warn("ApplicationLifecycleProjection: JobApplication [{}] not found for event [{}]", applicationId, envelope.getEventId());
            return;
        }

        JobApplication application = appOpt.get();
        EventType eventType;
        try {
            eventType = EventType.valueOf(envelope.getEventType());
        } catch (IllegalArgumentException ex) {
            log.warn("ApplicationLifecycleProjection: unmapped eventType [{}]", envelope.getEventType());
            return;
        }

        switch (eventType) {
            case HIRING_DECISION_APPROVED, JOB_OFFER_GENERATED, JOB_OFFER_ACCEPTED -> {
                if (application.getStatus() != ApplicationStatus.OFFER && application.getStatus() != ApplicationStatus.HIRED) {
                    log.info("ApplicationLifecycleProjection: updating application [{}] to OFFER state on event [{}]",
                            applicationId, eventType);
                    application.setStatus(ApplicationStatus.OFFER);
                    application.setUpdatedAt(LocalDateTime.now());
                    jobApplicationRepository.save(application);
                } else {
                    log.info("ApplicationLifecycleProjection: application [{}] already in state [{}], skipping duplicate update",
                            applicationId, application.getStatus());
                }
            }
            case FINAL_HIRING_CONFIRMED -> {
                if (application.getStatus() != ApplicationStatus.HIRED) {
                    log.info("ApplicationLifecycleProjection: updating application [{}] to HIRED state on FINAL_HIRING_CONFIRMED",
                            applicationId);
                    application.setStatus(ApplicationStatus.HIRED);
                    application.setUpdatedAt(LocalDateTime.now());
                    jobApplicationRepository.save(application);
                }
            }
            case JOB_OFFER_REJECTED -> {
                if (application.getStatus() != ApplicationStatus.REJECTED && application.getStatus() != ApplicationStatus.HIRED) {
                    log.info("ApplicationLifecycleProjection: updating application [{}] on JOB_OFFER_REJECTED", applicationId);
                    application.setStatus(ApplicationStatus.REJECTED);
                    application.setUpdatedAt(LocalDateTime.now());
                    jobApplicationRepository.save(application);
                }
            }
            default -> log.debug("ApplicationLifecycleProjection: no status transition needed for eventType [{}]", eventType);
        }
    }

    private Long extractApplicationId(EventEnvelope<Map<String, Object>> envelope) {
        Map<String, Object> payload = envelope.getPayload();
        if (payload != null && payload.containsKey("applicationId")) {
            Object val = payload.get("applicationId");
            if (val instanceof Number) {
                return ((Number) val).longValue();
            } else if (val != null) {
                try {
                    return Long.parseLong(val.toString());
                } catch (NumberFormatException ignored) {
                }
            }
        }

        if ("JobApplication".equalsIgnoreCase(envelope.getAggregateType()) && envelope.getAggregateId() != null) {
            try {
                return Long.parseLong(envelope.getAggregateId());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}

