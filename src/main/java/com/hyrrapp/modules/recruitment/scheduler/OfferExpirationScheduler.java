package com.hyrrapp.modules.recruitment.scheduler;

import com.hyrrapp.modules.recruitment.service.OfferDeliveryAndNegotiationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OfferExpirationScheduler {

    private final OfferDeliveryAndNegotiationService offerDeliveryAndNegotiationService;

    /**
     * Executes every 15 minutes to inspect extended job offers and expire those past their deadline.
     */
    @Scheduled(cron = "${app.recruitment.offer-expiration.cron:0 */15 * * * *}")
    public void runOfferExpirationCheck() {
        log.debug("Starting scheduled offer expiration scan...");
        try {
            int expiredCount = offerDeliveryAndNegotiationService.processExpiredOffers();
            if (expiredCount > 0) {
                log.info("OfferExpirationScheduler transitioned {} offers to EXPIRED status", expiredCount);
            }
        } catch (Exception e) {
            log.error("Error during scheduled offer expiration check: {}", e.getMessage(), e);
        }
    }
}

