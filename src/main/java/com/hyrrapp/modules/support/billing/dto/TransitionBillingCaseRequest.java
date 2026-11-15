package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransitionBillingCaseRequest {

    @NotBlank(message = "Target status is required")
    private String targetStatus;

    private String reason;
}

