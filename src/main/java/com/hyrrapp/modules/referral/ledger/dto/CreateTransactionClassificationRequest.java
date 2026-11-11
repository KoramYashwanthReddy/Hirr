package com.hyrrapp.modules.referral.ledger.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTransactionClassificationRequest {

    @NotBlank(message = "Classification code is required")
    @Pattern(regexp = "^[A-Z0-9_]{3,64}$", message = "Code must be uppercase alphanumeric with underscores")
    private String classificationCode;

    @NotBlank(message = "Name is required")
    @Size(max = 128, message = "Name must not exceed 128 characters")
    private String name;

    private String description;

    @NotBlank(message = "Source module is required")
    @Size(max = 64, message = "Source module must not exceed 64 characters")
    private String sourceModule;
}

