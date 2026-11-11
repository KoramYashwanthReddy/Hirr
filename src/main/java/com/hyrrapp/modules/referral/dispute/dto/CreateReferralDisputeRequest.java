package com.hyrrapp.modules.referral.dispute.dto;

import com.hyrrapp.modules.referral.dispute.enums.DisputeCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReferralDisputeRequest {

    @NotNull(message = "Referral submission ID is required")
    private Long referralSubmissionId;

    private Long creditAwardId;

    private String creditAwardReference;

    @NotNull(message = "Dispute category is required")
    private DisputeCategory disputeCategory;

    @NotBlank(message = "Dispute reason and explanation are required")
    @Size(min = 10, max = 3000, message = "Dispute explanation must be between 10 and 3000 characters")
    private String disputeReason;

    private BigDecimal expectedCredits;

    private BigDecimal actualCredits;
}

