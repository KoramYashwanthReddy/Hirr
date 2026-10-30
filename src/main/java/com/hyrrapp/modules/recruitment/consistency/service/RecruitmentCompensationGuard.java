package com.hyrrapp.modules.recruitment.consistency.service;

import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.recruitment.consistency.enums.CompensationEligibility;
import com.hyrrapp.modules.recruitment.entity.FinalHiringConfirmation;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Enforces business rules and policy authorization for compensating actions in recruitment workflows (Module 31).
 *
 * Guarantees that sensitive transitions (such as candidate-accepted offers and final hiring confirmations)
 * cannot be unilaterally reversed by automated distributed rollbacks.
 */
@Component
@Slf4j
public class RecruitmentCompensationGuard {

    /**
     * Evaluates whether an interview cancellation/compensation action is authorized.
     */
    public CompensationEligibility evaluateInterviewCompensation(Interview interview) {
        if (interview == null) {
            return CompensationEligibility.FORBIDDEN_POLICY;
        }

        if (interview.getStatus() == InterviewStatus.COMPLETED) {
            log.warn("Compensation rejected: Interview [{}] has already been COMPLETED", interview.getId());
            return CompensationEligibility.FORBIDDEN_POLICY;
        }

        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            log.info("Compensation redundant: Interview [{}] is already CANCELLED", interview.getId());
            return CompensationEligibility.FORBIDDEN_POLICY;
        }

        return CompensationEligibility.PERMITTED;
    }

    /**
     * Evaluates whether an offer retraction/compensation action is authorized.
     */
    public CompensationEligibility evaluateOfferCompensation(JobOffer offer) {
        if (offer == null) {
            return CompensationEligibility.FORBIDDEN_POLICY;
        }

        OfferStatus status = offer.getStatus();

        // Approved Rule: Candidate-accepted offers CANNOT be unilaterally reversed by automated compensation!
        if (status == OfferStatus.ACCEPTED) {
            log.error("Compensation blocked by business rule: JobOffer [{}] has already been ACCEPTED by candidate. " +
                    "Unilateral automated reversal is forbidden; requires formal HR/Legal manual intervention.", offer.getId());
            return CompensationEligibility.REQUIRES_MANUAL_INTERVENTION;
        }

        // Terminal states cannot be compensated
        if (status == OfferStatus.REJECTED || status == OfferStatus.DECLINED ||
                status == OfferStatus.EXPIRED || status == OfferStatus.WITHDRAWN ||
                status == OfferStatus.SUPERSEDED) {
            log.info("Compensation rejected: JobOffer [{}] is already in terminal state [{}]", offer.getId(), status);
            return CompensationEligibility.FORBIDDEN_POLICY;
        }

        // Pre-acceptance retraction is authorized
        return CompensationEligibility.PERMITTED;
    }

    /**
     * Evaluates whether a final hiring confirmation can be reversed.
     */
    public CompensationEligibility evaluateFinalHiringCompensation(FinalHiringConfirmation confirmation) {
        // Approved Rule: Final hiring confirmation is legally binding. Automated compensation is strictly forbidden!
        log.error("Compensation strictly FORBIDDEN: Reversal of FinalHiringConfirmation [{}] is prohibited by policy. " +
                "Any termination must proceed through formal employee offboarding procedures.",
                confirmation != null ? confirmation.getId() : "null");
        return CompensationEligibility.FORBIDDEN_POLICY;
    }
}

