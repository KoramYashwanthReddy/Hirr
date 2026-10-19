package com.hyrrapp.modules.billing.dto.superadmin;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Super Admin sensitive action execution request payload.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminAdminActionRequest {

    @NotBlank(message = "Action type is required")
    private String actionType; // e.g. VERIFY_PAYMENT_STATUS, RETRY_RECOVERY_CASE, REPLAY_WEBHOOK, RETRY_JOB, RESOLVE_DISCREPANCY

    private String targetIdentifier;

    private String reason;

    private boolean explicitConfirmation;

    private Map<String, Object> parameters;
}
