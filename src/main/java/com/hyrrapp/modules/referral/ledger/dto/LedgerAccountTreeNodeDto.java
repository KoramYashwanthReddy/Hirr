package com.hyrrapp.modules.referral.ledger.dto;

import com.hyrrapp.modules.referral.ledger.enums.AccountStatus;
import com.hyrrapp.modules.referral.ledger.enums.AccountType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerAccountTreeNodeDto {
    private Long id;
    private Long companyId;
    private String accountCode;
    private String accountName;
    private AccountType accountType;
    private String accountSubtype;
    private Long parentAccountId;
    private String accountPath;
    private String currency;
    private AccountStatus status;
    private Boolean isPostingAllowed;
    private Boolean isSystemAccount;
    private String description;

    @Builder.Default
    private List<LedgerAccountTreeNodeDto> children = new ArrayList<>();
}

