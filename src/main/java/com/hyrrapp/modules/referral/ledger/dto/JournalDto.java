package com.hyrrapp.modules.referral.ledger.dto;

import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JournalDto {
    private Long id;
    private String journalNumber;
    private Long companyId;
    private PostingStatus postingStatus;
    private String classificationCode;
    private String sourceModule;
    private String sourceEventReference;
    private String idempotencyKey;
    private String currency;
    private BigDecimal totalDebitAmount;
    private BigDecimal totalCreditAmount;
    private Integer entryCount;
    private String description;
    private Long reversalOfJournalId;
    private Long reversedByJournalId;
    private String compensationReason;
    private LocalDateTime postedAt;
    private Long postedByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<JournalEntryDto> entries;
}

