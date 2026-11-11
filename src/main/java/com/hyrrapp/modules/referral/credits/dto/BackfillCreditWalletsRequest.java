package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BackfillCreditWalletsRequest {

    @Builder.Default
    private boolean backfillIndividualUsers = true;

    @Builder.Default
    private boolean backfillVerifiedCompanies = true;

    @Min(value = 1, message = "Batch size must be at least 1")
    @Max(value = 500, message = "Batch size cannot exceed 500")
    @Builder.Default
    private Integer batchSize = 100;

    private String reason;
}

