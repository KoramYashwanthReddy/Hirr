package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryRecoveryActionRequest {

    /**
     * Action to execute: RETRY_NOW, CANCEL, DEAD_LETTER
     */
    private String action;

    /**
     * Mandatory operator justification for manual recovery
     */
    private String reason;
}

