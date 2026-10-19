package com.hyrrapp.modules.recommendation.integration.event;

import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.recommendation.event.RecommendationFeedbackEvent;
import com.hyrrapp.modules.recommendation.event.service.RecommendationEventUpdateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Event listener for Module 27: Event-Driven Recommendation Updates & Domain Event Integration.
 * Consumes internal domain events and feedback events to trigger targeted cache evictions,
 * matching state synchronizations, and profile recalibrations without synchronous coupling.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecommendationEventListener {

    private final RecommendationEventUpdateService eventUpdateService;

    /**
     * Listens to HirrApp DomainEvents (jobs, applications, interviews, verification, skills).
     */
    @EventListener
    public void handleDomainEvent(DomainEvent event) {
        if (event == null) {
            return;
        }
        try {
            eventUpdateService.processDomainEvent(event);
        } catch (Exception ex) {
            log.error("Unhandled error processing DomainEvent [{}] in RecommendationEventListener: {}",
                    event.getEventType(), ex.getMessage(), ex);
        }
    }

    /**
     * Listens to recommendation feedback, dismissals, and suppression events.
     */
    @EventListener
    public void handleRecommendationFeedback(RecommendationFeedbackEvent event) {
        if (event == null || event.getUserId() == null) {
            return;
        }
        try {
            eventUpdateService.processFeedbackEvent(event);
        } catch (Exception ex) {
            log.error("Unhandled error processing RecommendationFeedbackEvent in RecommendationEventListener: {}",
                    ex.getMessage(), ex);
        }
    }
}
