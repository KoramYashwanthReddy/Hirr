package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewRefundInquiryRequest {

    @NotBlank(message = "Review action is required (e.g. ESCALATE_TO_FINANCE, APPROVE_BY_FINANCE, REJECT)")
    private String reviewAction;

    private String notes;

    private String escalationReference;
}

