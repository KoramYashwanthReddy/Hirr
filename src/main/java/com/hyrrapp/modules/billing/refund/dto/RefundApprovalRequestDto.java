package com.hyrrapp.modules.billing.refund.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundApprovalRequestDto {
    @NotBlank(message = "Action must be APPROVE or REJECT")
    private String action; // APPROVE, REJECT

    private String notes;
}
