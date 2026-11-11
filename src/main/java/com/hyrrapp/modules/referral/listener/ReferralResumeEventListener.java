package com.hyrrapp.modules.referral.listener;

import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.referral.service.ReferralResumeIntelligenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReferralResumeEventListener {

    private final ReferralResumeIntelligenceService referralResumeIntelligenceService;

    @EventListener
    public void onDomainEvent(DomainEvent event) {
        if (event == null || event.getEventType() == null) {
            return;
        }

        String eventName = event.getEventType().name();
        if (event.getEventType() == EventType.CANDIDATE_RESUME_UPLOADED ||
                "CANDIDATE_RESUME_UPLOADED".equalsIgnoreCase(eventName) ||
                "candidate.resume.uploaded".equalsIgnoreCase(eventName) ||
                "candidate.resume.version_created".equalsIgnoreCase(eventName)) {

            Map<String, Object> payload = event.getPayload();
            if (payload == null) {
                return;
            }

            Long candidateId = extractLong(payload.get("candidateId"));
            if (candidateId == null) {
                candidateId = event.getUserId();
            }

            Long resumeId = extractLong(payload.get("resumeId"));
            Integer version = extractInteger(payload.get("version"));

            if (candidateId != null && resumeId != null) {
                log.info("Received resume event {} for candidateId: {}, resumeId: {}, version: {}",
                        event.getEventId(), candidateId, resumeId, version);
                try {
                    referralResumeIntelligenceService.handleCandidateResumeEvent(
                            event.getEventId(),
                            eventName,
                            candidateId,
                            resumeId,
                            version
                    );
                } catch (Exception ex) {
                    log.error("Failed to process resume event {}: {}", event.getEventId(), ex.getMessage(), ex);
                }
            }
        }
    }

    private Long extractLong(Object val) {
        if (val instanceof Number num) {
            return num.longValue();
        } else if (val instanceof String str) {
            try {
                return Long.parseLong(str);
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private Integer extractInteger(Object val) {
        if (val instanceof Number num) {
            return num.intValue();
        } else if (val instanceof String str) {
            try {
                return Integer.parseInt(str);
            } catch (NumberFormatException ignored) {}
        }
        return 1;
    }
}

