package com.hyrrapp.modules.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationReportDto {
    private LocalDateTime executedAt;
    private long totalSubscriptionsScanned;
    private long subscriptionsLinkedToAccount;
    private long totalInvoicesScanned;
    private long invoicesLinkedToAccount;
    private long newlyCreatedAccountsCount;
    private long ambiguousRecordsCount;
    private List<String> ambiguousRecordDetails;
}
