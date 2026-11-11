package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditTransactionDisplayCategory;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditSourceType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * Filter request for user-facing credit transaction history and audit views (Module 72).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditTransactionHistoryQueryRequest {

    private CreditTransactionDisplayCategory displayCategory;
    private HirrCreditTransactionType transactionType;
    private HirrCreditSourceType sourceType;

    /**
     * Optional filter by direction: "CREDIT", "DEBIT", or "ALL".
     */
    private String direction;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime toDate;

    private String searchKeyword;
    private String businessOperationReference;
    private String transactionReference;
}

