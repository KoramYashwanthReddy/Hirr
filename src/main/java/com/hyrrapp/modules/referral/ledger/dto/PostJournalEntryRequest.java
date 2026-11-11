package com.hyrrapp.modules.referral.ledger.dto;

import com.hyrrapp.modules.referral.ledger.enums.EntryDirection;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PostJournalEntryRequest {

    @NotBlank(message = "Account code is required")
    @Size(max = 64, message = "Account code must not exceed 64 characters")
    private String accountCode;

    @Size(max = 128, message = "Account name must not exceed 128 characters")
    private String accountName;

    @NotNull(message = "Direction (DEBIT or CREDIT) is required")
    private EntryDirection direction;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.0001", message = "Amount must be greater than zero")
    private BigDecimal amount;

    @Size(min = 3, max = 10, message = "Currency code must be valid ISO code")
    private String currency;

    private Long companyId;

    @Size(max = 255, message = "Memo must not exceed 255 characters")
    private String memo;
}

