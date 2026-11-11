package com.hyrrapp.modules.billing.renewal;

import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RenewalExecutionSummaryDto {
    private int totalScanned;
    private int renewedCount;
    private int failedCount;
    private int paymentRequiredCount;
    private int expiredOrCancelledCount;
    private int reclaimedLeasesCount;
    private int detailsOmitted;
    private LocalDateTime executedAt;
    @Builder.Default
    private List<String> details = new ArrayList<>();
}
