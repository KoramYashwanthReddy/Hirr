package com.hyrrapp.modules.hiringmanager.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequisitionDecisionRequest {

    /**
     * Optional decision notes or rationale (mandatory for REJECT and CHANGES_REQUESTED).
     */
    private String notes;

    /**
     * Feedback notes specifically for CHANGES_REQUESTED.
     */
    private String feedback;

    /**
     * Reason for rejection.
     */
    private String reason;

    /**
     * Optional optimistic locking version.
     */
    private Long version;
}
