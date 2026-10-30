package com.hyrrapp.modules.billing.diagnostics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageReconciliationResultDto {

    private String reconciliationScope; // "ACCOUNT", "ALL_ACCOUNTS", "PERIOD"
    private int totalAccountsChecked;
    private int discrepanciesDetected;
    private int discrepanciesResolved;
    private boolean fullyReconciled;

    @Builder.Default
    private List<String> details = new ArrayList<>();

    private String executedBy;
    private LocalDateTime executedAt;
}

