package com.hyrrapp.modules.billing.dto.ledger;

import com.hyrrapp.modules.billing.entity.FinancialAdjustmentStatus;
import com.hyrrapp.modules.billing.entity.FinancialAdjustmentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialAdjustmentResponseDto {

    private Long id;
    private String adjustmentReference;
    private Long billingAccountId;
    private FinancialAdjustmentType adjustmentType;
    private BigDecimal amount;
    private String currency;
    private FinancialAdjustmentStatus status;
    private String reason;
    private String requestedBy;
    private String approvedBy;
    private String approvalNotes;
    private Long ledgerEntryId;
    private LocalDateTime createdAt;
    private LocalDateTime approvedAt;
    private LocalDateTime postedAt;
}
