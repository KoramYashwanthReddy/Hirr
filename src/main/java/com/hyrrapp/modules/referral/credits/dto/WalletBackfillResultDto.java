package com.hyrrapp.modules.referral.credits.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WalletBackfillResultDto {

    private String backfillReference;
    private int usersExaminedCount;
    private int individualWalletsCreatedCount;
    private int individualWalletsSkippedCount;
    private int companiesExaminedCount;
    private int companyWalletsCreatedCount;
    private int companyWalletsSkippedCount;
    private Long initiatedByUserId;
    private LocalDateTime executedAt;
}

