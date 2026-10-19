package com.hyrrapp.modules.billing.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StartTrialRequest {

    @NotNull(message = "Plan ID is required to start a trial")
    private Long planId;

    private Long planVersionId;

    private Long billingAccountId;
}
