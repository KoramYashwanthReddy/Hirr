package com.hyrrapp.modules.referral.ledger.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class PostClassifiedTransactionRequest {

    private Long companyId;

    @NotBlank(message = "Transaction classification code is required")
    @Size(max = 64, message = "Classification code must not exceed 64 characters")
    private String classificationCode;

    private String subType;

    @NotBlank(message = "Source module is required")
    @Size(max = 64, message = "Source module must not exceed 64 characters")
    private String sourceModule;

    @NotBlank(message = "Source event reference is required")
    @Size(max = 128, message = "Source event reference must not exceed 128 characters")
    private String sourceEventReference;

    @NotBlank(message = "Idempotency key is required")
    @Size(max = 128, message = "Idempotency key must not exceed 128 characters")
    private String idempotencyKey;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.0001", message = "Amount must be strictly positive")
    private BigDecimal amount;

    @NotBlank(message = "Currency is required")
    @Size(min = 3, max = 10, message = "Currency must be valid 3-letter ISO code")
    private String currency;

    @Size(max = 512, message = "Description must not exceed 512 characters")
    private String description;

    @Size(max = 255, message = "Memo must not exceed 255 characters")
    private String memo;

    private LocalDateTime effectiveDate;
}

