package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReopenBillingCaseRequest {

    @NotBlank(message = "Reopen reason is required")
    private String reason;

    private String notes;
}

