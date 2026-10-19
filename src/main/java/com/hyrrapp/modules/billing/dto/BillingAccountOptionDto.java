package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingAccountType;
import lombok.*;

/**
 * DTO representing an eligible billing account available to the customer during checkout.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingAccountOptionDto {

    private Long billingAccountId;
    private String accountNumber;
    private String accountName;
    private BillingAccountType accountType;
    private Long companyId;
    private String companyName;
    private String role;
    private boolean canManageBilling;
    private boolean isDefault;
}
