package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveBillingCaseRequest {

    @NotBlank(message = "Resolution outcome is required")
    private String outcome;

    @NotBlank(message = "Resolution notes are required")
    private String notes;
}

