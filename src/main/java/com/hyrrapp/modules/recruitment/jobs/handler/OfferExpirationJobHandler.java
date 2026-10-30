package com.hyrrapp.modules.recruitment.jobs.handler;

import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.handler.JobExecutionContext;
import com.hyrrapp.modules.jobs.handler.JobExecutionResult;
import com.hyrrapp.modules.jobs.handler.JobHandler;
import com.hyrrapp.modules.recruitment.service.OfferDeliveryAndNegotiationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class OfferExpirationJobHandler implements JobHandler {

    private final OfferDeliveryAndNegotiationService offerDeliveryAndNegotiationService;

    @Override
    public JobType getJobType() {
        return JobType.OFFER_EXPIRATION_SCAN;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        log.info("Executing OFFER_EXPIRATION_SCAN background job");

        try {
            int expiredCount = offerDeliveryAndNegotiationService.processExpiredOffers();
            log.info("OfferExpirationJobHandler completed: transitioned {} offers to EXPIRED", expiredCount);
            return JobExecutionResult.success("Processed expired offers. Total expired: " + expiredCount);
        } catch (Exception ex) {
            log.error("Offer expiration processing encountered error: {}", ex.getMessage(), ex);
            return JobExecutionResult.transientFailure("Error executing offer expiration: " + ex.getMessage());
        }
    }
}

