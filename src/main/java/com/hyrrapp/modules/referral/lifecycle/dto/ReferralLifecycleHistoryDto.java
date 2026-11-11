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
public class ReferralLifecycleHistoryDto {
    private Long id;
    private Long referralSubmissionId;
    private ReferralTransitionId transitionId;
    private ReferralLifecycleState fromState;
    private ReferralLifecycleState toState;
    private Long actorUserId;
    private String actorRole;
    private String reason;
    private String correlationId;
    private String idempotencyKey;
    private LocalDateTime occurredAt;
    private String metadata;
}

