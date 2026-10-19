package com.hyrrapp.modules.billing.dto.ledger;

import com.hyrrapp.modules.billing.entity.FinancialLedgerAccountCategory;
import com.hyrrapp.modules.billing.entity.FinancialLedgerDirection;
import com.hyrrapp.modules.billing.entity.FinancialLedgerEntryEntity;
import com.hyrrapp.modules.billing.entity.FinancialLedgerEntryType;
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
public class FinancialLedgerEntryResponseDto {

    private Long id;
    private String entryReference;
    private String postingGroupId;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private FinancialLedgerAccountCategory accountCategory;
    private FinancialLedgerEntryType entryType;
    private FinancialLedgerDirection direction;
    private BigDecimal amount;
    private BigDecimal signedAmount;
    private BigDecimal balanceAfter;
    private String currency;
    private String idempotencyKey;
    private String sourceTransactionType;
    private String sourceTransactionId;
    private String businessReason;
    private Long reversalOfEntryId;
    private String createdBy;
    private LocalDateTime createdAt;

    public static FinancialLedgerEntryResponseDto fromEntity(FinancialLedgerEntryEntity entity) {
        if (entity == null) {
            return null;
        }
        return FinancialLedgerEntryResponseDto.builder()
                .id(entity.getId())
                .entryReference(entity.getEntryReference())
                .postingGroupId(entity.getPostingGroupId())
                .billingAccountId(entity.getBillingAccountId())
                .companyId(entity.getCompanyId())
                .userId(entity.getUserId())
                .accountCategory(entity.getAccountCategory())
                .entryType(entity.getEntryType())
                .direction(entity.getDirection())
                .amount(entity.getAmount())
                .signedAmount(entity.getSignedAmount())
                .balanceAfter(entity.getBalanceAfter())
                .currency(entity.getCurrency())
                .idempotencyKey(entity.getIdempotencyKey())
                .sourceTransactionType(entity.getSourceTransactionType())
                .sourceTransactionId(entity.getSourceTransactionId())
                .businessReason(entity.getBusinessReason())
                .reversalOfEntryId(entity.getReversalOfEntryId())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
