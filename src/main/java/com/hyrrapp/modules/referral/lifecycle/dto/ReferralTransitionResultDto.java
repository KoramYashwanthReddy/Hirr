package com.hyrrapp.modules.referral.lifecycle.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReferralTransitionResultDto {
    private Long submissionId;
    private ReferralLifecycleState previousState;
    private ReferralLifecycleState newState;
    private ReferralTransitionId transitionId;
    private Long version;
    private LocalDateTime occurredAt;
    private String correlationId;
    private boolean success;
    private String message;
}

