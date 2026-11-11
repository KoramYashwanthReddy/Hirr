package com.hyrrapp.modules.referral.ledger.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PostJournalRequest {

    private Long companyId;

    @Size(max = 64, message = "Classification code must not exceed 64 characters")
    private String classificationCode;

    @NotBlank(message = "Source module is required")
    @Size(max = 64, message = "Source module must not exceed 64 characters")
    private String sourceModule;

    @NotBlank(message = "Source event reference is required")
    @Size(max = 128, message = "Source event reference must not exceed 128 characters")
    private String sourceEventReference;

    @NotBlank(message = "Idempotency key is required")
    @Size(max = 128, message = "Idempotency key must not exceed 128 characters")
    private String idempotencyKey;

    @NotBlank(message = "Currency is required")
    @Size(min = 3, max = 10, message = "Currency must be valid 3-letter ISO code")
    private String currency;

    @Size(max = 512, message = "Description must not exceed 512 characters")
    private String description;

    @NotEmpty(message = "A journal must contain at least two entries")
    @Size(min = 2, message = "A journal must contain at least two entries")
    @Valid
    private List<PostJournalEntryRequest> entries;
}

