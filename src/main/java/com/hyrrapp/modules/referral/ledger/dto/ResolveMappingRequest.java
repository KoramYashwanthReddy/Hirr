package com.hyrrapp.modules.referral.ledger.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveMappingRequest {
    private Long companyId;

    @NotBlank(message = "Transaction classification code is required")
    private String classificationCode;

    @Builder.Default
    private String currency = "USD";
}

