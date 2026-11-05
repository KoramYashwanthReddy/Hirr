package com.hyrrapp.jobs.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.search.outbox.SearchOutboxAction;
import com.hyrrapp.common.search.outbox.SearchOutboxPayload;
import com.hyrrapp.common.search.outbox.SearchOutboxStatus;
import com.hyrrapp.jobs.model.JobPosting;
import com.hyrrapp.jobs.security.JobsPrincipal;
import com.hyrrapp.config.CorrelationContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Service responsible for creating and persisting search outbox events atomically
 * within the active business mutation transaction in hyrrapp-jobs-service (Module 13).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobSearchOutboxService {

    public static final String JOB_SEARCH_EVENT_TYPE = "hirrapp.search.job.v1";
    public static final String AGGREGATE_TYPE_JOB = "JOB";

    private final JobSearchOutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    /**
     * Records a search-relevant job mutation event into the durable outbox table.
     * Operates with Propagation.REQUIRED to ensure it commits or rolls back
     * together with the authoritative business mutation.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public JobSearchOutboxEvent recordJobEvent(JobPosting job, SearchOutboxAction action, JobsPrincipal principal) {
        Objects.requireNonNull(job, "JobPosting must not be null");
        Objects.requireNonNull(job.getId(), "JobPosting id must not be null");
        Objects.requireNonNull(job.getCompanyId(), "JobPosting companyId must not be null");
        Objects.requireNonNull(action, "SearchOutboxAction must not be null");

        SearchOutboxPayload payload = buildSearchPayload(job);

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize search outbox payload for job {}", job.getId(), e);
            throw new IllegalStateException("Failed to serialize search outbox payload", e);
        }

        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now();

        String correlationId = CorrelationContext.getCorrelationId();
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        JobSearchOutboxEvent event = JobSearchOutboxEvent.builder()
                .eventId(eventId)
                .eventType(JOB_SEARCH_EVENT_TYPE)
                .schemaVersion(1)
                .aggregateType(AGGREGATE_TYPE_JOB)
                .aggregateId(job.getId())
                .tenantId(job.getCompanyId())
                .action(action)
                .aggregateVersion(job.getVersion())
                .correlationId(correlationId)
                .causationId(null)
                .payload(payloadJson)
                .status(SearchOutboxStatus.PENDING)
                .occurredAt(now)
                .createdAt(now)
                .build();

        JobSearchOutboxEvent saved = outboxRepository.save(event);

        log.info("Recorded search outbox event {} for job #{} (company #{}, action {}, version {})",
                saved.getEventId(), job.getId(), job.getCompanyId(), action, job.getVersion());

        return saved;
    }

    private SearchOutboxPayload buildSearchPayload(JobPosting job) {
        boolean isPublic = Boolean.TRUE.equals(job.getIsPublic());
        boolean discoverable = job.getStatus() != null && job.getStatus().isPubliclyDiscoverable() && isPublic;
        String visibility = discoverable ? "PUBLIC" : "COMPANY_INTERNAL";

        SearchOutboxPayload payload = SearchOutboxPayload.builder()
                .aggregateId(String.valueOf(job.getId()))
                .aggregateType(AGGREGATE_TYPE_JOB)
                .tenantId(job.getCompanyId())
                .title(job.getTitle() != null ? job.getTitle().trim() : "Untitled Position")
                .status(job.getStatus() != null ? job.getStatus().name() : "DRAFT")
                .isPublic(isPublic)
                .visibility(visibility)
                .build();

        if (job.getDepartment() != null) payload.addAttribute("department", job.getDepartment().trim());
        if (job.getLocation() != null) payload.addAttribute("location", job.getLocation().trim());
        if (job.getEmploymentType() != null) payload.addAttribute("employmentType", job.getEmploymentType().trim());
        if (job.getWorkplaceType() != null) payload.addAttribute("workplaceType", job.getWorkplaceType().trim());
        if (job.getExperienceLevel() != null) payload.addAttribute("experienceLevel", job.getExperienceLevel().trim());
        if (job.getSkillsRequired() != null) payload.addAttribute("skillsRequired", job.getSkillsRequired().trim());
        if (job.getCurrency() != null) payload.addAttribute("currency", job.getCurrency().trim());
        if (job.getMinSalary() != null) payload.addAttribute("minSalary", job.getMinSalary());
        if (job.getMaxSalary() != null) payload.addAttribute("maxSalary", job.getMaxSalary());

        return payload;
    }
}
