package com.hyrrapp.modules.referral.ledger.dto;

import com.hyrrapp.modules.referral.ledger.enums.AccountType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class CreateLedgerAccountRequest {

    @NotBlank(message = "Account code is required")
    @Pattern(regexp = "^[A-Za-z0-9_-]{3,64}$", message = "Account code must be alphanumeric with dashes/underscores (3-64 chars)")
    private String accountCode;

    @NotBlank(message = "Account name is required")
    @Size(max = 128, message = "Account name must not exceed 128 characters")
    private String accountName;

    @NotNull(message = "Account type is required")
    private AccountType accountType;

    @Size(max = 64, message = "Account subtype must not exceed 64 characters")
    private String accountSubtype;

    private Long parentAccountId;

    @Size(min = 3, max = 10, message = "Currency must be valid ISO code")
    @Builder.Default
    private String currency = "USD";

    @Builder.Default
    private Boolean isPostingAllowed = true;

    @Size(max = 512, message = "Description must not exceed 512 characters")
    private String description;
}

