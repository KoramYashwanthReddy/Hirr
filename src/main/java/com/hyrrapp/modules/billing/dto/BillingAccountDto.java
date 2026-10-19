package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingAccountStatus;
import com.hyrrapp.modules.billing.entity.BillingAccountType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingAccountDto {
    private Long id;
    private String accountNumber;
    private BillingAccountType accountType;
    private Long userId;
    private Long companyId;
    private String billingName;
    private String billingEmail;
    private String billingPhone;
    private String billingAddress;
    private String taxId;
    private String currency;
    private BillingAccountStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private long activeSubscriptionCount;
    private long totalInvoiceCount;
}
