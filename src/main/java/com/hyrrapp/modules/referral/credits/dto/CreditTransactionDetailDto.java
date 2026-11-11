package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Detailed transaction view with permission-governed audit evidence (Module 72 Section 5 & 9).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditTransactionDetailDto {

    private String transactionReference;
    private Long accountPositionId;
    private String walletReference;
    private HirrCreditAccountType accountType;
    private Long companyId;
    private Long ownerUserId;

    private HirrCreditTransactionType transactionType;
    private CreditTransactionDisplayCategory displayCategory;
    private String displayTitle;
    private String displayDescription;

    private BigDecimal creditAmount;
    private BigDecimal signedCreditDelta;
    private String direction;

    private BigDecimal pendingBefore;
    private BigDecimal pendingAfter;
    private BigDecimal availableBefore;
    private BigDecimal availableAfter;
    private BigDecimal reservedBefore;
    private BigDecimal reservedAfter;

    private String transactionStatus;
    private String businessOperationReference;
    private String relatedTransactionReference;
    private String compensatingTransactionReference;
    private String creditAwardReference;
    private String policyReference;
    private Integer policyVersion;
    private String safePolicyDescription;

    private LocalDateTime createdAt;
    private LocalDateTime effectiveDate;
    private LocalDateTime expiryDate;

    // Privileged Audit Evidence (only populated for authorized platform/company admins)
    private Long actorUserId;
    private String actorRole;
    private String idempotencyKey;
    private String sourceEventReference;
    private String rawReason;
    private boolean privilegedEvidenceIncluded;
}

