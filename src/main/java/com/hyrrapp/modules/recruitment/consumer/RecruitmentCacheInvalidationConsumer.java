package com.hyrrapp.modules.recruitment.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.recruitment.cache.RecruitmentCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Event-driven cache invalidation consumer (Module 36).
 * Automatically purges stale cached recruitment summaries and job overviews upon domain lifecycle events.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentCacheInvalidationConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "hyrrapp-recruitment.cache-invalidation";

    private final RecruitmentCacheService recruitmentCacheService;
    private final JobApplicationRepository jobApplicationRepository;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        if (eventType == null) return false;
        return switch (eventType) {
            case APPLICATION_CREATED,
                 APPLICATION_SUBMITTED,
                 APPLICATION_STATUS_CHANGED,
                 STAGE_CHANGED,
                 APPLICATION_WITHDRAWN,
                 INTERVIEW_CREATED,
                 INTERVIEW_CANCELLED,
                 INTERVIEW_COMPLETED,
                 INTERVIEW_RESCHEDULED,
                 JOB_OFFER_GENERATED,
                 JOB_OFFER_DELIVERED,
                 JOB_OFFER_ACCEPTED,
                 JOB_OFFER_REJECTED,
                 JOB_OFFER_EXPIRED,
                 FINAL_HIRING_CONFIRMED -> true;
            default -> false;
        };
    }

    @Override
    @Transactional
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("CacheInvalidationConsumer: skipped empty envelope");
            return;
        }

        Map<String, Object> payload = envelope.getPayload();
        Long companyId = extractCompanyId(envelope, payload);
        if (companyId == null) {
            log.debug("CacheInvalidationConsumer: unable to resolve companyId for event [{}], skipping invalidation",
                    envelope.getEventId());
            return;
        }

        Long jobId = extractJobId(payload);

        log.debug("CacheInvalidationConsumer: invalidating recruitment caches for companyId=[{}] jobId=[{}]", companyId, jobId);
        recruitmentCacheService.evictTenantRecruitmentCaches(companyId);
        if (jobId != null) {
            recruitmentCacheService.evictJobCaches(companyId, jobId);
        }
    }

    private Long extractCompanyId(EventEnvelope<Map<String, Object>> envelope, Map<String, Object> payload) {
        Long companyId = extractLong(payload, "companyId", "tenantId");
        if (companyId != null) return companyId;

        if (envelope.getTenantId() != null) {
            return envelope.getTenantId();
        }

        Long applicationId = extractLong(payload, "applicationId", "id");
        if (applicationId != null) {
            return jobApplicationRepository.findById(applicationId)
                    .map(JobApplication::getCompanyId)
                    .orElse(null);
        }
        return null;
    }

    private Long extractJobId(Map<String, Object> payload) {
        return extractLong(payload, "jobId");
    }

    private Long extractLong(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object val = map.get(key);
            if (val instanceof Number n) return n.longValue();
            if (val instanceof String s) {
                try {
                    return Long.parseLong(s);
                } catch (NumberFormatException ignored) {}
            }
        }
        return null;
    }
}

