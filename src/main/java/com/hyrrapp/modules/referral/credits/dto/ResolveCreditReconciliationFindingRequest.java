package com.hyrrapp.modules.referral.credits.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveCreditReconciliationFindingRequest {
    /**
     * Supported resolution actions:
     * - AUTO_REPAIR
     * - COMPENSATE_CREDITS
     * - RELEASE_RESERVATION
     * - CONSUME_RESERVATION
     * - RECONCILE_WALLET_BALANCE
     * - MARK_MANUALLY_RESOLVED
     * - DISMISS_AS_VALID
     */
    private String resolutionAction;
    private String resolutionNotes;
    private String idempotencyKey;
}

