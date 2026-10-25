package com.hyrrapp.applications.service;

import com.hyrrapp.applications.model.JobApplication;
import com.hyrrapp.common.event.EventEnvelope;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;

@Slf4j
@Service
public class ApplicationOutboxService {

    // In-memory ledger of published events for verification and test assertions
    private final List<EventEnvelope> publishedEvents = new CopyOnWriteArrayList<>();

    public void publishApplicationEvent(String eventType, JobApplication app, Long actorId, String actorEmail, String actorRole) {
        if (app == null) return;

        Map<String, Object> payload = new HashMap<>();
        payload.put("applicationId", app.getId());
        payload.put("jobId", app.getJobId());
        payload.put("companyId", app.getCompanyId());
        payload.put("companyName", app.getCompanyName());
        payload.put("jobTitle", app.getJobTitle());
        payload.put("candidateUserId", app.getUserId());
        payload.put("candidateEmail", app.getCandidateEmail());
        payload.put("candidateName", app.getCandidateName());
        payload.put("status", app.getStatus() != null ? app.getStatus().name() : null);
        payload.put("resumeDocumentId", app.getResumeDocumentId());
        payload.put("formVersionId", app.getFormVersionId());
        payload.put("actorId", actorId);
        payload.put("actorEmail", actorEmail);
        payload.put("actorRole", actorRole);
        payload.put("timestamp", Instant.now().toString());

        EventEnvelope envelope = EventEnvelope.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(String.valueOf(app.getId()))
                .tenantId(app.getCompanyId())
                .correlationId(UUID.randomUUID().toString())
                .payload(payload)
                .occurredAt(Instant.now())
                .build();

        publishedEvents.add(envelope);
        log.info("Application Outbox Event recorded: type={}, applicationId={}, jobId={}, tenantId={}",
                eventType, app.getId(), app.getJobId(), app.getCompanyId());
    }

    public List<EventEnvelope> getPublishedEvents() {
        return List.copyOf(publishedEvents);
    }

    public void clearEvents() {
        publishedEvents.clear();
    }
}
