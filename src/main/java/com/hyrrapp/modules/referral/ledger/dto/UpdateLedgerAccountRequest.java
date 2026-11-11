package com.hyrrapp.modules.referral.ledger.dto;

import com.hyrrapp.modules.referral.ledger.enums.AccountStatus;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateLedgerAccountRequest {

    @Size(max = 128, message = "Account name must not exceed 128 characters")
    private String accountName;

    @Size(max = 64, message = "Account subtype must not exceed 64 characters")
    private String accountSubtype;

    private Long parentAccountId;

    private AccountStatus status;

    private Boolean isPostingAllowed;

    @Size(max = 512, message = "Description must not exceed 512 characters")
    private String description;
}

