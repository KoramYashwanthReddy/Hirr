package com.hyrrapp.modules.referral.ledger.reconciliation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrialBalanceReportDto {

    private Long companyId;
    private String currency;
    private BigDecimal totalDebits;
    private BigDecimal totalCredits;
    private BigDecimal difference;
    private boolean isBalanced;
    private LocalDateTime generatedAt;
    @Builder.Default
    private List<TrialBalanceAccountLineDto> accounts = new ArrayList<>();
}

