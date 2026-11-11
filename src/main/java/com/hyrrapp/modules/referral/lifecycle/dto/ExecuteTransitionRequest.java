package com.hyrrapp.modules.referral.lifecycle.dto;

import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExecuteTransitionRequest {

    @NotNull(message = "transitionId is required")
    private ReferralTransitionId transitionId;

    private ReferralLifecycleState targetState;

    private Long expectedVersion;

    private String reason;

    private String idempotencyKey;

    private String correlationId;

    private Map<String, Object> metadata;
}

