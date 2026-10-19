package com.hyrrapp.modules.billing.security;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionAuthorizationServiceImpl implements SubscriptionAuthorizationService {

    private final BillingOwnershipGuard billingOwnershipGuard;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BillingSecurityAuthorizationAuditRepository securityAuditRepository;

    @Override
    public User resolvePrincipal(Authentication auth) {
        return billingOwnershipGuard.resolvePrincipal(auth);
    }

    @Override
    public boolean isPlatformAdmin(User user) {
        return billingOwnershipGuard.isPlatformAdmin(user);
    }

    @Override
    public void assertSuperAdmin(Authentication auth, String action) {
        try {
            billingOwnershipGuard.assertSuperAdmin(auth);
            User actor = resolvePrincipal(auth);
            recordSecurityAudit(actor, action, "PLATFORM", "GLOBAL", "GLOBAL",
                    "ALLOWED_SUPER_ADMIN", "INFO", null, null);
        } catch (TenantAccessViolationException ex) {
            User actor = safeResolvePrincipal(auth);
            recordSecurityAudit(actor, action, "PLATFORM", "GLOBAL", "GLOBAL",
                    "DENIED_INSUFFICIENT_ROLE", "HIGH", ex.getMessage(), null);
            throw ex;
        }
    }

    @Override
    public void assertPlatformAdmin(Authentication auth, String action) {
        try {
            billingOwnershipGuard.assertPlatformAdmin(auth);
            User actor = resolvePrincipal(auth);
            recordSecurityAudit(actor, action, "PLATFORM", "GLOBAL", "GLOBAL",
                    "ALLOWED_PLATFORM_ADMIN", "INFO", null, null);
        } catch (TenantAccessViolationException ex) {
            User actor = safeResolvePrincipal(auth);
            recordSecurityAudit(actor, action, "PLATFORM", "GLOBAL", "GLOBAL",
                    "DENIED_INSUFFICIENT_ROLE", "HIGH", ex.getMessage(), null);
            throw ex;
        }
    }

    @Override
    public SubscriptionEntity assertCanAccessSubscription(Authentication auth, Long subscriptionId, String action) {
        try {
            SubscriptionEntity sub = billingOwnershipGuard.assertCanAccessSubscription(auth, subscriptionId);
            User actor = resolvePrincipal(auth);
            if (isPlatformAdmin(actor)) {
                recordSecurityAudit(actor, action, "SUBSCRIPTION", String.valueOf(subscriptionId),
                        sub.getCompanyId() != null ? String.valueOf(sub.getCompanyId()) : null,
                        "ALLOWED_PRIVILEGED_ADMIN", "MEDIUM", "Platform Admin cross-tenant read", null);
            }
            return sub;
        } catch (TenantAccessViolationException ex) {
            User actor = safeResolvePrincipal(auth);
            recordSecurityAudit(actor, action, "SUBSCRIPTION", String.valueOf(subscriptionId), null,
                    "DENIED_IDOR_ATTEMPT", "HIGH", ex.getMessage(), null);
            throw ex;
        }
    }

    @Override
    public SubscriptionEntity assertCanManageSubscription(Authentication auth, Long subscriptionId, String action) {
        SubscriptionEntity sub = assertCanAccessSubscription(auth, subscriptionId, action);
        if (sub.getBillingAccountId() != null) {
            try {
                billingOwnershipGuard.assertCanManageBillingAccount(auth, sub.getBillingAccountId());
            } catch (TenantAccessViolationException ex) {
                User actor = safeResolvePrincipal(auth);
                recordSecurityAudit(actor, action, "SUBSCRIPTION", String.valueOf(subscriptionId),
                        String.valueOf(sub.getBillingAccountId()),
                        "DENIED_INSUFFICIENT_PERMISSION", "HIGH", ex.getMessage(), null);
                throw ex;
            }
        }
        return sub;
    }

    @Override
    public BillingAccountEntity assertCanAccessBillingAccount(Authentication auth, Long accountId, String action) {
        try {
            BillingAccountEntity account = billingOwnershipGuard.assertCanAccessBillingAccount(auth, accountId);
            User actor = resolvePrincipal(auth);
            if (isPlatformAdmin(actor)) {
                recordSecurityAudit(actor, action, "BILLING_ACCOUNT", String.valueOf(accountId),
                        account.getCompanyId() != null ? String.valueOf(account.getCompanyId()) : null,
                        "ALLOWED_PRIVILEGED_ADMIN", "MEDIUM", "Platform Admin cross-tenant read", null);
            }
            return account;
        } catch (TenantAccessViolationException ex) {
            User actor = safeResolvePrincipal(auth);
            recordSecurityAudit(actor, action, "BILLING_ACCOUNT", String.valueOf(accountId), null,
                    "DENIED_IDOR_ATTEMPT", "HIGH", ex.getMessage(), null);
            throw ex;
        }
    }

    @Override
    public BillingAccountEntity assertCanManageBillingAccount(Authentication auth, Long accountId, String action) {
        try {
            BillingAccountEntity account = billingOwnershipGuard.assertCanManageBillingAccount(auth, accountId);
            User actor = resolvePrincipal(auth);
            if (isPlatformAdmin(actor)) {
                recordSecurityAudit(actor, action, "BILLING_ACCOUNT", String.valueOf(accountId),
                        account.getCompanyId() != null ? String.valueOf(account.getCompanyId()) : null,
                        "ALLOWED_PRIVILEGED_ADMIN", "HIGH", "Platform Admin cross-tenant manage", null);
            }
            return account;
        } catch (TenantAccessViolationException ex) {
            User actor = safeResolvePrincipal(auth);
            recordSecurityAudit(actor, action, "BILLING_ACCOUNT", String.valueOf(accountId), null,
                    "DENIED_IDOR_ATTEMPT", "HIGH", ex.getMessage(), null);
            throw ex;
        }
    }

    @Override
    public InvoiceEntity assertCanAccessInvoice(Authentication auth, Long invoiceId, String action) {
        try {
            InvoiceEntity invoice = billingOwnershipGuard.assertCanAccessInvoice(auth, invoiceId);
            User actor = resolvePrincipal(auth);
            if (isPlatformAdmin(actor)) {
                recordSecurityAudit(actor, action, "INVOICE", String.valueOf(invoiceId),
                        invoice.getCompanyId() != null ? String.valueOf(invoice.getCompanyId()) : null,
                        "ALLOWED_PRIVILEGED_ADMIN", "MEDIUM", "Platform Admin cross-tenant invoice view", null);
            }
            return invoice;
        } catch (TenantAccessViolationException ex) {
            User actor = safeResolvePrincipal(auth);
            recordSecurityAudit(actor, action, "INVOICE", String.valueOf(invoiceId), null,
                    "DENIED_IDOR_ATTEMPT", "HIGH", ex.getMessage(), null);
            throw ex;
        }
    }

    @Override
    public void assertCanAccessCompanyBilling(Authentication auth, Long companyId, String action) {
        try {
            billingOwnershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        } catch (TenantAccessViolationException ex) {
            User actor = safeResolvePrincipal(auth);
            recordSecurityAudit(actor, action, "COMPANY", String.valueOf(companyId), String.valueOf(companyId),
                    "DENIED_UNAUTHORIZED_TENANT", "HIGH", ex.getMessage(), null);
            throw ex;
        }
    }

    @Override
    public void assertBillingPermission(Authentication auth, Long companyId, BillingPermission permission, String action) {
        try {
            billingOwnershipGuard.assertBillingPermission(auth, companyId, permission);
        } catch (TenantAccessViolationException ex) {
            User actor = safeResolvePrincipal(auth);
            recordSecurityAudit(actor, action, "COMPANY_BILLING_PERMISSION", permission.name(), String.valueOf(companyId),
                    "DENIED_INSUFFICIENT_PERMISSION", "HIGH", ex.getMessage(), null);
            throw ex;
        }
    }

    @Override
    public void assertCompanyOwner(Authentication auth, Long companyId, String action) {
        try {
            billingOwnershipGuard.assertCompanyOwner(auth, companyId);
        } catch (TenantAccessViolationException ex) {
            User actor = safeResolvePrincipal(auth);
            recordSecurityAudit(actor, action, "COMPANY_OWNER", String.valueOf(companyId), String.valueOf(companyId),
                    "DENIED_INSUFFICIENT_ROLE", "HIGH", ex.getMessage(), null);
            throw ex;
        }
    }

    @Override
    public void assertCanAccessTransaction(Authentication auth, PaymentTransactionEntity tx, String action) {
        try {
            billingOwnershipGuard.assertCanAccessTransaction(auth, tx);
        } catch (TenantAccessViolationException ex) {
            User actor = safeResolvePrincipal(auth);
            String txId = tx != null ? String.valueOf(tx.getId()) : "null";
            recordSecurityAudit(actor, action, "PAYMENT_TRANSACTION", txId, null,
                    "DENIED_IDOR_ATTEMPT", "HIGH", ex.getMessage(), null);
            throw ex;
        }
    }

    @Override
    public void assertCanAccessQuota(Authentication auth, Long billingAccountId, String action) {
        assertCanManageBillingAccount(auth, billingAccountId, action);
    }

    @Override
    public void recordSecurityAudit(User actor, String action, String resourceType, String resourceId,
                                    String tenantId, String outcome, String severity, String denialReason, String ipAddress) {
        if (securityAuditRepository == null) return;
        try {
            String auditId = "SEC-AUD-" + UUID.randomUUID().toString();
            BillingSecurityAuthorizationAuditEntity audit = BillingSecurityAuthorizationAuditEntity.builder()
                    .auditId(auditId)
                    .actorUserId(actor != null ? actor.getId() : null)
                    .actorEmail(actor != null && actor.getEmail() != null ? actor.getEmail() : "anonymous")
                    .action(action != null ? action : "AUTHORIZATION_CHECK")
                    .resourceType(resourceType != null ? resourceType : "UNKNOWN")
                    .resourceId(resourceId)
                    .tenantId(tenantId)
                    .outcome(outcome != null ? outcome : "DENIED")
                    .severity(severity != null ? severity : "HIGH")
                    .denialReason(denialReason)
                    .ipAddress(ipAddress)
                    .createdAt(LocalDateTime.now())
                    .build();
            securityAuditRepository.save(audit);
            log.warn("SECURITY AUDIT [{}]: actor={} action={} resource={}:{} outcome={} reason={}",
                    auditId, audit.getActorEmail(), action, resourceType, resourceId, outcome, denialReason);
        } catch (Exception ex) {
            log.error("Failed to persist billing security authorization audit: {}", ex.getMessage());
        }
    }

    private User safeResolvePrincipal(Authentication auth) {
        try {
            return billingOwnershipGuard.resolvePrincipal(auth);
        } catch (Exception ex) {
            return null;
        }
    }
}
