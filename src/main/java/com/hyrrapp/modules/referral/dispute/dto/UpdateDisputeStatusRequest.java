package com.hyrrapp.modules.referral.dispute.dto;

import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateDisputeStatusRequest {

    @NotNull(message = "Target status is required")
    private DisputeStatus targetStatus;

    private String notes;
}

