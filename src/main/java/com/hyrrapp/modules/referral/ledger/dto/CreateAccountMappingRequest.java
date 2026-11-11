package com.hyrrapp.modules.referral.ledger.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAccountMappingRequest {

    @NotBlank(message = "Transaction classification code is required")
    private String classificationCode;

    @NotBlank(message = "Debit account code is required")
    private String debitAccountCode;

    @NotBlank(message = "Credit account code is required")
    private String creditAccountCode;

    @Size(min = 3, max = 10, message = "Currency must be valid ISO code")
    @Builder.Default
    private String currency = "USD";

    private LocalDateTime effectiveFrom;

    private LocalDateTime effectiveUntil;

    @Size(max = 512, message = "Description must not exceed 512 characters")
    private String description;
}

