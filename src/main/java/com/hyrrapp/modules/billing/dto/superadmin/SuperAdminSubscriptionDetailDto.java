package com.hyrrapp.modules.billing.dto.superadmin;

import com.hyrrapp.modules.billing.dto.AccountEntitlementsSummaryDto;
import com.hyrrapp.modules.billing.dto.BillingAccountDto;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.RefundEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Super Admin 360-degree operational investigation view for a specific subscription.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminSubscriptionDetailDto {

    private SuperAdminSubscriptionSummaryDto subscription;
    private BillingAccountDto billingAccount;
    private SubscriptionPlanEntity plan;
    private List<SuperAdminPaymentTransactionDto> recentTransactions;
    private List<InvoiceEntity> recentInvoices;
    private List<RefundEntity> recentRefunds;
    private List<SuperAdminRecoveryCaseDto> recoveryCases;
    private AccountEntitlementsSummaryDto entitlements;
    private List<SuperAdminReconciliationDto> reconciliationDiscrepancies;
}
