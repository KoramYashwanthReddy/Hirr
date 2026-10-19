package com.hyrrapp.modules.billing.security;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import org.springframework.security.core.Authentication;

/**
 * Centralized Subscription Authorization & Ownership Enforcement Engine (Module 41).
 * Enforces end-to-end 7-layer authorization, IDOR/BOLA protection, tenant boundary isolation,
 * and immutable security audit persistence for all subscription and billing operations.
 */
public interface SubscriptionAuthorizationService {

    /**
     * Resolves the authenticated user principal from the Spring Security context.
     * Fails closed if the authentication is missing, anonymous, or invalid.
     */
    User resolvePrincipal(Authentication auth);

    /**
     * Checks if the user has platform administrator privileges (ADMIN or SUPER_ADMIN).
     */
    boolean isPlatformAdmin(User user);

    /**
     * Enforces that the caller has SUPER_ADMIN role.
     */
    void assertSuperAdmin(Authentication auth, String action);

    /**
     * Enforces that the caller has platform admin privileges.
     */
    void assertPlatformAdmin(Authentication auth, String action);

    /**
     * Asserts that the authenticated caller has valid access to the given subscription.
     * Enforces individual ownership or active company membership (OWNER/ADMIN).
     */
    SubscriptionEntity assertCanAccessSubscription(Authentication auth, Long subscriptionId, String action);

    /**
     * Asserts that the caller has mutation privileges (cancel, renew, plan change) on the subscription.
     */
    SubscriptionEntity assertCanManageSubscription(Authentication auth, Long subscriptionId, String action);

    /**
     * Asserts that the caller has read access to the specified billing account.
     */
    BillingAccountEntity assertCanAccessBillingAccount(Authentication auth, Long accountId, String action);

    /**
     * Asserts that the caller has management/modification privileges over the specified billing account.
     */
    BillingAccountEntity assertCanManageBillingAccount(Authentication auth, Long accountId, String action);

    /**
     * Asserts that the caller has access to the specified invoice snapshot and downloads.
     */
    InvoiceEntity assertCanAccessInvoice(Authentication auth, Long invoiceId, String action);

    /**
     * Asserts company-level billing access with delegated billing permission support.
     */
    void assertCanAccessCompanyBilling(Authentication auth, Long companyId, String action);

    /**
     * Asserts that the caller possesses a specific granular BillingPermission within a company.
     */
    void assertBillingPermission(Authentication auth, Long companyId, BillingPermission permission, String action);

    /**
     * Asserts that the caller is the Company Owner.
     */
    void assertCompanyOwner(Authentication auth, Long companyId, String action);

    /**
     * Asserts access to a payment transaction record.
     */
    void assertCanAccessTransaction(Authentication auth, PaymentTransactionEntity tx, String action);

    /**
     * Asserts that the caller owns or manages the billing account associated with a quota operation.
     */
    void assertCanAccessQuota(Authentication auth, Long billingAccountId, String action);

    /**
     * Records an immutable security authorization audit record.
     */
    void recordSecurityAudit(User actor, String action, String resourceType, String resourceId,
                             String tenantId, String outcome, String severity, String denialReason, String ipAddress);
}
