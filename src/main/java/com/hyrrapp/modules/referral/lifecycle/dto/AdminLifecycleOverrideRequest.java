package com.hyrrapp.modules.referral.lifecycle.dto;

import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminLifecycleOverrideRequest {

    @NotNull(message = "targetState is required")
    private ReferralLifecycleState targetState;

    @NotBlank(message = "Administrative reason is mandatory for overrides")
    private String reason;

    private Long expectedVersion;

    private String idempotencyKey;

    private Map<String, Object> metadata;
}

