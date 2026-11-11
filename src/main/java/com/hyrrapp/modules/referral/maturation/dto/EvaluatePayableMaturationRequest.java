package com.hyrrapp.modules.referral.maturation.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvaluatePayableMaturationRequest {

    private String idempotencyKey;

    @Builder.Default
    private Boolean forceEvaluation = false;

    private String reason;
}

