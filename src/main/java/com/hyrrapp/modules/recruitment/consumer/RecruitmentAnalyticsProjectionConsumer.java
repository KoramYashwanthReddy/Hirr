package com.hyrrapp.modules.recruitment.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.recruitment.analytics.entity.RecruitmentAnalyticsDailyMetric;
import com.hyrrapp.modules.recruitment.analytics.repository.RecruitmentAnalyticsDailyMetricRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

/**
 * Event consumer that continuously updates the pre-aggregated daily metrics read model (Module 35).
 * Consumes transactional outbox events from Modules 24-34 to provide low-latency analytics.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentAnalyticsProjectionConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "hyrrapp-recruitment.analytics-projection";

    private final RecruitmentAnalyticsDailyMetricRepository dailyMetricRepository;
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
                 INTERVIEW_COMPLETED,
                 INTERVIEW_CANCELLED,
                 INTERVIEW_RESCHEDULED,
                 INTERVIEW_NO_SHOW,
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
            log.warn("RecruitmentAnalyticsProjection: skipped empty envelope");
            return;
        }

        Map<String, Object> payload = envelope.getPayload();
        Long companyId = extractCompanyId(envelope, payload);
        if (companyId == null) {
            log.debug("RecruitmentAnalyticsProjection: unable to resolve companyId for event [{}], skipping projection",
                    envelope.getEventId());
            return;
        }

        LocalDate eventDate = resolveEventDate(envelope);
        RecruitmentAnalyticsDailyMetric metric = dailyMetricRepository
                .findByCompanyIdAndMetricDate(companyId, eventDate)
                .orElseGet(() -> RecruitmentAnalyticsDailyMetric.builder()
                        .companyId(companyId)
                        .metricDate(eventDate)
                        .build());

        EventType eventType = resolveEventType(envelope);
        if (eventType == null) return;

        applyEventToMetric(metric, eventType, payload);
        dailyMetricRepository.save(metric);
        log.debug("RecruitmentAnalyticsProjection: updated metrics for companyId=[{}] date=[{}] event=[{}]",
                companyId, eventDate, eventType);
    }

    private void applyEventToMetric(RecruitmentAnalyticsDailyMetric metric, EventType eventType, Map<String, Object> payload) {
        switch (eventType) {
            case APPLICATION_CREATED, APPLICATION_SUBMITTED ->
                    metric.setApplicationsReceived(metric.getApplicationsReceived() + 1);

            case APPLICATION_STATUS_CHANGED, STAGE_CHANGED -> {
                String newStatus = extractString(payload, "newStatus", "status", "stage");
                if (newStatus != null) {
                    String upper = newStatus.toUpperCase();
                    if (upper.contains("SCREEN") || upper.contains("SHORTLIST")) {
                        metric.setScreeningsCompleted(metric.getScreeningsCompleted() + 1);
                    } else if (upper.contains("REJECT")) {
                        metric.setRejectionsIssued(metric.getRejectionsIssued() + 1);
                    } else if (upper.contains("WITHDRAW")) {
                        metric.setWithdrawalsRecorded(metric.getWithdrawalsRecorded() + 1);
                    } else if (upper.contains("HIRE")) {
                        metric.setHiresConfirmed(metric.getHiresConfirmed() + 1);
                    }
                }
            }

            case APPLICATION_WITHDRAWN ->
                    metric.setWithdrawalsRecorded(metric.getWithdrawalsRecorded() + 1);

            case INTERVIEW_CREATED ->
                    metric.setInterviewsScheduled(metric.getInterviewsScheduled() + 1);

            case INTERVIEW_COMPLETED ->
                    metric.setInterviewsCompleted(metric.getInterviewsCompleted() + 1);

            case INTERVIEW_CANCELLED ->
                    metric.setInterviewsCancelled(metric.getInterviewsCancelled() + 1);

            case JOB_OFFER_GENERATED ->
                    metric.setOffersGenerated(metric.getOffersGenerated() + 1);

            case JOB_OFFER_DELIVERED ->
                    metric.setOffersDelivered(metric.getOffersDelivered() + 1);

            case JOB_OFFER_ACCEPTED ->
                    metric.setOffersAccepted(metric.getOffersAccepted() + 1);

            case JOB_OFFER_REJECTED -> {
                metric.setOffersRejected(metric.getOffersRejected() + 1);
                metric.setRejectionsIssued(metric.getRejectionsIssued() + 1);
            }

            case JOB_OFFER_EXPIRED ->
                    metric.setOffersExpired(metric.getOffersExpired() + 1);

            case FINAL_HIRING_CONFIRMED ->
                    metric.setHiresConfirmed(metric.getHiresConfirmed() + 1);

            default -> {
                // Other supported events like RESCHEDULED, NO_SHOW
            }
        }
    }

    private Long extractCompanyId(EventEnvelope<Map<String, Object>> envelope, Map<String, Object> payload) {
        Long companyId = extractLong(payload, "companyId", "tenantId");
        if (companyId != null) return companyId;

        // Try envelope tenant
        if (envelope.getTenantId() != null) {
            return envelope.getTenantId();
        }

        // Try resolving via applicationId
        Long applicationId = extractLong(payload, "applicationId", "id");
        if (applicationId != null) {
            return jobApplicationRepository.findById(applicationId)
                    .map(JobApplication::getCompanyId)
                    .orElse(null);
        }
        return null;
    }

    private LocalDate resolveEventDate(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope.getOccurredAt() != null) {
            return LocalDate.ofInstant(envelope.getOccurredAt(), ZoneOffset.UTC);
        }
        return LocalDate.now(ZoneOffset.UTC);
    }

    private EventType resolveEventType(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope.getEventType() == null) return null;
        String raw = envelope.getEventType().trim().toUpperCase().replace('.', '_');
        try {
            return EventType.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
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

    private String extractString(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object val = map.get(key);
            if (val != null) return val.toString();
        }
        return null;
    }
}
