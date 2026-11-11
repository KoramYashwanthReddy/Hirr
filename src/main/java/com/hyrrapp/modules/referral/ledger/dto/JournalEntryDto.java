package com.hyrrapp.modules.referral.ledger.dto;

import com.hyrrapp.modules.referral.ledger.enums.EntryDirection;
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
public class JournalEntryDto {
    private Long id;
    private Long journalId;
    private Integer entrySequence;
    private String accountCode;
    private String accountName;
    private EntryDirection direction;
    private BigDecimal amount;
    private String currency;
    private Long companyId;
    private String memo;
    private LocalDateTime createdAt;
}

