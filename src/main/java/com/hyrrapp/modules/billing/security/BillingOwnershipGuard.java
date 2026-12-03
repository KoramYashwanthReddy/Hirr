package com.hyrrapp.modules.billing.security;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.BillingAccountNotFoundException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.BillingAccountType;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.Optional;

/**
 * Centralized Security Guard for Multi-Tenant Billing Account and Customer Ownership.
 * Strictly enforces tenant boundaries, role-based billing management permissions,
 * and defends against Insecure Direct Object Reference (IDOR) attacks.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BillingOwnershipGuard {

    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingAuditLogRepository auditLogRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.permission.repository.BillingPermissionAssignmentRepository permissionAssignmentRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BillingSecurityAuthorizationAuditRepository securityAuditRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.security.abuse.BillingAbuseDetectionEngine abuseDetectionEngine;

    public User resolvePrincipal(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null
                || "anonymousUser".equalsIgnoreCase(auth.getName())) {
            throw new TenantAccessViolationException("Authentication is required to access billing resources");
        }
        if (userRepository == null) {
            return buildUserFromAuth(auth);
        }
        return userRepository.findByEmail(auth.getName().trim().toLowerCase())
                .orElseGet(() -> buildUserFromAuth(auth));
    }

    private User buildUserFromAuth(Authentication auth) {
        Long userId = (auth.getDetails() instanceof Long uid) ? uid : null;
        Role role = Role.USER;
        if (auth.getAuthorities() != null) {
            for (var authority : auth.getAuthorities()) {
                String authName = authority.getAuthority();
                if (authName.contains("SUPER_ADMIN")) {
                    role = Role.SUPER_ADMIN;
                } else if (authName.contains("SYSTEM_ADMIN")) {
                    role = Role.SYSTEM_ADMIN;
                } else if (authName.contains("ADMIN")) {
                    role = Role.ADMIN;
                }
            }
        }
        return User.builder()
                .id(userId)
                .email(auth.getName())
                .role(role)
                .build();
    }

    public boolean isPlatformAdmin(User user) {
        return user.getRole() == Role.ADMIN || user.getRole() == Role.SYSTEM_ADMIN || user.getRole() == Role.SUPER_ADMIN
                || user.getRole() == Role.FINANCE_ADMIN || user.getRole() == Role.BILLING_ADMIN;
    }

    public void assertSuperAdmin(Authentication auth) {
        User actor = resolvePrincipal(auth);
        if (actor.getRole() != Role.SUPER_ADMIN && actor.getRole() != Role.SYSTEM_ADMIN && actor.getRole() != Role.FINANCE_ADMIN && actor.getRole() != Role.BILLING_ADMIN) {
            throw new TenantAccessViolationException("Access denied: elevated system role required");
        }
    }

    public void assertPlatformAdmin(Authentication auth) {
        User actor = resolvePrincipal(auth);
        if (!isPlatformAdmin(actor)) {
            throw new TenantAccessViolationException("Access denied: ADMIN or SUPER_ADMIN role required");
        }
    }

    public void assertCompanyAccess(Authentication auth, Long companyId) {
        if (companyId == null) return;
        User actor = resolvePrincipal(auth);
        if (isPlatformAdmin(actor)) {
            return;
        }
        if (companyMemberRepository == null) {
            return;
        }
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new TenantAccessViolationException("Access denied: You are not an active member of this company"));

        if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
            throw new TenantAccessViolationException("Access denied: Only Company Owners or Admins can access company billing");
        }
    }

    public void verifySubscriptionAccess(SubscriptionEntity subscription) {
        Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        verifySubscriptionAccess(auth, subscription);
    }

    public void verifySubscriptionAccess(Authentication auth, SubscriptionEntity subscription) {
        if (subscription == null) {
            throw new TenantAccessViolationException("Subscription cannot be null");
        }
        User actor = resolvePrincipal(auth);

        if (isPlatformAdmin(actor)) {
            logAdminPrivilegedAccess(actor, "ACCESS_SUBSCRIPTION", "Subscription", subscription.getId());
            return;
        }

        if (subscription.getCompanyId() != null) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(subscription.getCompanyId(), actor.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElseThrow(() -> new TenantAccessViolationException("Access denied: You are not an active member of this company"));

            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                throw new TenantAccessViolationException("Access denied: Only Company Owners or Admins can view company subscriptions");
            }
            return;
        }

        if (subscription.getUserId() != null) {
            if (!Objects.equals(actor.getId(), subscription.getUserId())) {
                log.warn("IDOR ATTEMPT: User {} attempted to access subscription {} owned by user {}",
                        actor.getId(), subscription.getId(), subscription.getUserId());
                throw new TenantAccessViolationException("Access denied: You do not own this subscription");
            }
            return;
        }

        throw new TenantAccessViolationException("Access denied: Subscription ownership is unassigned or invalid");
    }

    public BillingAccountEntity assertCanAccessBillingAccount(Authentication auth, Long accountId) {
        User actor = resolvePrincipal(auth);
        BillingAccountEntity account = billingAccountRepository.findById(accountId)
                .orElseThrow(() -> new BillingAccountNotFoundException("Billing account not found: " + accountId));

        if (isPlatformAdmin(actor)) {
            logAdminPrivilegedAccess(actor, "ACCESS_BILLING_ACCOUNT", "BillingAccount", accountId);
            return account;
        }

        if (account.getAccountType() == BillingAccountType.INDIVIDUAL) {
            if (!Objects.equals(actor.getId(), account.getUserId())) {
                log.warn("IDOR ATTEMPT: User {} attempted to access individual billing account {} owned by user {}",
                        actor.getId(), accountId, account.getUserId());
                recordSecurityAudit(actor, "ACCESS_BILLING_ACCOUNT", "BILLING_ACCOUNT", String.valueOf(accountId),
                        null, "DENIED_IDOR_ATTEMPT", "HIGH", "User attempted to access individual billing account owned by user " + account.getUserId());
                throw new TenantAccessViolationException("Access denied: You do not own this billing account");
            }
            return account;
        }

        if (account.getAccountType() == BillingAccountType.COMPANY) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(account.getCompanyId(), actor.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElseThrow(() -> {
                        recordSecurityAudit(actor, "ACCESS_BILLING_ACCOUNT", "COMPANY", String.valueOf(account.getCompanyId()),
                                String.valueOf(account.getCompanyId()), "DENIED_UNAUTHORIZED_TENANT", "HIGH", "Not an active member of company " + account.getCompanyId());
                        return new TenantAccessViolationException("Access denied: You are not an active member of this company");
                    });

            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                log.warn("SECURITY ALERT: User {} with role {} attempted to view company billing account {}",
                        actor.getId(), member.getRole(), accountId);
                recordSecurityAudit(actor, "ACCESS_BILLING_ACCOUNT", "COMPANY", String.valueOf(account.getCompanyId()),
                        String.valueOf(account.getCompanyId()), "DENIED_INSUFFICIENT_ROLE", "HIGH", "Role " + member.getRole() + " lacks billing view privilege");
                throw new TenantAccessViolationException("Access denied: Your company role is not authorized to view billing details");
            }
            return account;
        }

        throw new TenantAccessViolationException("Access denied: Unsupported billing account type");
    }

    public BillingAccountEntity assertCanManageBillingAccount(Authentication auth, Long accountId) {
        User actor = resolvePrincipal(auth);
        BillingAccountEntity account = billingAccountRepository.findById(accountId)
                .orElseThrow(() -> new BillingAccountNotFoundException("Billing account not found: " + accountId));

        if (isPlatformAdmin(actor)) {
            logAdminPrivilegedAccess(actor, "MANAGE_BILLING_ACCOUNT", "BillingAccount", accountId);
            return account;
        }

        if (account.getAccountType() == BillingAccountType.INDIVIDUAL) {
            if (!Objects.equals(actor.getId(), account.getUserId())) {
                log.warn("IDOR ATTEMPT: User {} attempted to modify individual billing account {} owned by user {}",
                        actor.getId(), accountId, account.getUserId());
                recordSecurityAudit(actor, "MANAGE_BILLING_ACCOUNT", "BILLING_ACCOUNT", String.valueOf(accountId),
                        null, "DENIED_IDOR_ATTEMPT", "HIGH", "User attempted to modify individual billing account owned by user " + account.getUserId());
                throw new TenantAccessViolationException("Access denied: You do not own this billing account");
            }
            return account;
        }

        if (account.getAccountType() == BillingAccountType.COMPANY) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(account.getCompanyId(), actor.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElseThrow(() -> {
                        recordSecurityAudit(actor, "MANAGE_BILLING_ACCOUNT", "COMPANY", String.valueOf(account.getCompanyId()),
                                String.valueOf(account.getCompanyId()), "DENIED_UNAUTHORIZED_TENANT", "HIGH", "Not an active member of company " + account.getCompanyId());
                        return new TenantAccessViolationException("Access denied: You are not an active member of this company");
                    });

            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                log.warn("SECURITY ALERT: User {} with role {} attempted to manage company billing account {}",
                        actor.getId(), member.getRole(), accountId);
                recordSecurityAudit(actor, "MANAGE_BILLING_ACCOUNT", "COMPANY", String.valueOf(account.getCompanyId()),
                        String.valueOf(account.getCompanyId()), "DENIED_INSUFFICIENT_ROLE", "HIGH", "Role " + member.getRole() + " lacks billing manage privilege");
                throw new TenantAccessViolationException("Access denied: Only Company Owners or Admins can modify billing details");
            }
            return account;
        }

        throw new TenantAccessViolationException("Access denied: Unsupported billing account type");
    }

    public SubscriptionEntity assertCanAccessSubscription(Authentication auth, Long subscriptionId) {
        User actor = resolvePrincipal(auth);
        SubscriptionEntity subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new TenantAccessViolationException("Subscription not found or access denied"));

        if (isPlatformAdmin(actor)) {
            logAdminPrivilegedAccess(actor, "ACCESS_SUBSCRIPTION", "Subscription", subscriptionId);
            return subscription;
        }

        if (subscription.getCompanyId() != null) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(subscription.getCompanyId(), actor.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElseThrow(() -> {
                        recordSecurityAudit(actor, "ACCESS_SUBSCRIPTION", "COMPANY", String.valueOf(subscription.getCompanyId()),
                                String.valueOf(subscription.getCompanyId()), "DENIED_UNAUTHORIZED_TENANT", "HIGH", "Not an active member of company " + subscription.getCompanyId());
                        return new TenantAccessViolationException("Access denied: You are not an active member of this company");
                    });

            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                recordSecurityAudit(actor, "ACCESS_SUBSCRIPTION", "SUBSCRIPTION", String.valueOf(subscriptionId),
                        String.valueOf(subscription.getCompanyId()), "DENIED_INSUFFICIENT_ROLE", "HIGH", "Role " + member.getRole() + " lacks subscription view privilege");
                throw new TenantAccessViolationException("Access denied: Only Company Owners or Admins can view company subscriptions");
            }
            return subscription;
        }

        if (subscription.getUserId() != null) {
            if (!Objects.equals(actor.getId(), subscription.getUserId())) {
                log.warn("IDOR ATTEMPT: User {} attempted to access subscription {} owned by user {}",
                        actor.getId(), subscriptionId, subscription.getUserId());
                recordSecurityAudit(actor, "ACCESS_SUBSCRIPTION", "SUBSCRIPTION", String.valueOf(subscriptionId),
                        null, "DENIED_IDOR_ATTEMPT", "HIGH", "Subscription owned by user " + subscription.getUserId());
                throw new TenantAccessViolationException("Access denied: You do not own this subscription");
            }
            return subscription;
        }

        throw new TenantAccessViolationException("Access denied: Subscription ownership is unassigned or invalid");
    }

    public InvoiceEntity assertCanAccessInvoice(Authentication auth, Long invoiceId) {
        User actor = resolvePrincipal(auth);
        InvoiceEntity invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new TenantAccessViolationException("Invoice not found or access denied"));

        if (isPlatformAdmin(actor)) {
            logAdminPrivilegedAccess(actor, "ACCESS_INVOICE", "Invoice", invoiceId);
            return invoice;
        }

        if (invoice.getCompanyId() != null) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(invoice.getCompanyId(), actor.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElseThrow(() -> {
                        recordSecurityAudit(actor, "ACCESS_INVOICE", "COMPANY", String.valueOf(invoice.getCompanyId()),
                                String.valueOf(invoice.getCompanyId()), "DENIED_UNAUTHORIZED_TENANT", "HIGH", "Not an active member of company " + invoice.getCompanyId());
                        return new TenantAccessViolationException("Access denied: You are not an active member of this company");
                    });

            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                recordSecurityAudit(actor, "ACCESS_INVOICE", "INVOICE", String.valueOf(invoiceId),
                        String.valueOf(invoice.getCompanyId()), "DENIED_INSUFFICIENT_ROLE", "HIGH", "Role " + member.getRole() + " lacks invoice view privilege");
                throw new TenantAccessViolationException("Access denied: Only Company Owners or Admins can view invoices");
            }
            return invoice;
        }

        if (invoice.getUserId() != null) {
            if (!Objects.equals(actor.getId(), invoice.getUserId())) {
                log.warn("IDOR ATTEMPT: User {} attempted to access invoice {} owned by user {}",
                        actor.getId(), invoiceId, invoice.getUserId());
                recordSecurityAudit(actor, "ACCESS_INVOICE", "INVOICE", String.valueOf(invoiceId),
                        null, "DENIED_IDOR_ATTEMPT", "HIGH", "Invoice owned by user " + invoice.getUserId());
                throw new TenantAccessViolationException("Access denied: You do not own this invoice");
            }
            return invoice;
        }

        throw new TenantAccessViolationException("Access denied: Invoice ownership is unassigned or invalid");
    }

    public void assertCanAccessCompanyBilling(Authentication auth, Long companyId) {
        User actor = resolvePrincipal(auth);
        if (isPlatformAdmin(actor)) {
            logAdminPrivilegedAccess(actor, "ACCESS_COMPANY_BILLING", "Company", companyId);
            return;
        }

        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new TenantAccessViolationException("Access denied: You are not an active member of this company"));

        if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
            boolean hasDelegated = permissionAssignmentRepository != null &&
                    !permissionAssignmentRepository.findByCompanyIdAndUserIdAndStatus(
                            companyId, actor.getId(), com.hyrrapp.modules.billing.permission.BillingPermissionAssignmentStatus.ACTIVE).isEmpty();
            if (!hasDelegated) {
                log.warn("SECURITY ALERT: User {} with role {} attempted to access company billing for company {}",
                        actor.getId(), member.getRole(), companyId);
                throw new TenantAccessViolationException("Access denied: Only Company Owners or Admins can access billing");
            }
        }
    }

    public void assertBillingPermission(Authentication auth, Long companyId, com.hyrrapp.modules.billing.permission.BillingPermission permission) {
        User actor = resolvePrincipal(auth);
        if (isPlatformAdmin(actor)) {
            return;
        }

        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new TenantAccessViolationException("Access denied: You are not an active member of this company"));

        if (member.getRole() == CompanyRole.COMPANY_OWNER) {
            return;
        }

        if (member.getRole() == CompanyRole.COMPANY_ADMIN && !permission.isHighRisk()) {
            return;
        }

        boolean hasDelegated = permissionAssignmentRepository != null &&
                permissionAssignmentRepository.existsByCompanyIdAndUserIdAndPermissionAndStatus(
                        companyId, actor.getId(), permission, com.hyrrapp.modules.billing.permission.BillingPermissionAssignmentStatus.ACTIVE);

        if (!hasDelegated) {
            log.warn("SECURITY ALERT: User {} missing billing permission {} for company {}",
                    actor.getId(), permission.name(), companyId);
            recordSecurityAudit(actor, "ENFORCE_BILLING_PERMISSION", "COMPANY_PERMISSION", permission.name(),
                    String.valueOf(companyId), "DENIED_INSUFFICIENT_PERMISSION", "HIGH", "Missing delegated permission " + permission.name());
            throw new TenantAccessViolationException("Access denied: Missing required billing permission " + permission.name());
        }
    }

    public void assertCompanyOwner(Authentication auth, Long companyId) {
        User actor = resolvePrincipal(auth);
        if (isPlatformAdmin(actor)) {
            logAdminPrivilegedAccess(actor, "TRANSFER_COMPANY_BILLING_OWNERSHIP", "Company", companyId);
            return;
        }

        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> {
                    recordSecurityAudit(actor, "ASSERT_COMPANY_OWNER", "COMPANY", String.valueOf(companyId),
                            String.valueOf(companyId), "DENIED_UNAUTHORIZED_TENANT", "HIGH", "Not an active member of company " + companyId);
                    return new TenantAccessViolationException("Access denied: You are not an active member of this company");
                });

        if (member.getRole() != CompanyRole.COMPANY_OWNER) {
            log.warn("SECURITY ALERT: User {} with role {} attempted to execute owner-restricted billing action for company {}",
                    actor.getId(), member.getRole(), companyId);
            recordSecurityAudit(actor, "ASSERT_COMPANY_OWNER", "COMPANY", String.valueOf(companyId),
                    String.valueOf(companyId), "DENIED_INSUFFICIENT_ROLE", "HIGH", "Role " + member.getRole() + " is not COMPANY_OWNER");
            throw new TenantAccessViolationException("Access denied: Only the Company Owner can perform this billing action");
        }
    }


    public void assertCanAccessTransaction(Authentication auth, PaymentTransactionEntity tx) {
        if (tx == null) {
            throw new TenantAccessViolationException("Transaction not found or access denied");
        }
        User actor = resolvePrincipal(auth);
        if (isPlatformAdmin(actor)) {
            logAdminPrivilegedAccess(actor, "ACCESS_TRANSACTION", "PaymentTransaction", tx.getId());
            return;
        }

        if (tx.getCustomerType() == PlanAudience.COMPANY) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(tx.getCustomerId(), actor.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElseThrow(() -> {
                        recordSecurityAudit(actor, "ACCESS_TRANSACTION", "COMPANY", String.valueOf(tx.getCustomerId()),
                                String.valueOf(tx.getCustomerId()), "DENIED_UNAUTHORIZED_TENANT", "HIGH", "Not an active member of company " + tx.getCustomerId());
                        return new TenantAccessViolationException("Access denied: You are not an active member of this company");
                    });

            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                log.warn("SECURITY ALERT: User {} with role {} attempted to access company transaction {}",
                        actor.getId(), member.getRole(), tx.getId());
                recordSecurityAudit(actor, "ACCESS_TRANSACTION", "PAYMENT_TRANSACTION", String.valueOf(tx.getId()),
                        String.valueOf(tx.getCustomerId()), "DENIED_INSUFFICIENT_ROLE", "HIGH", "Role " + member.getRole() + " lacks transaction view privilege");
                throw new TenantAccessViolationException("Access denied: Only Company Owners or Admins can view company transactions");
            }
            return;
        }

        if (tx.getCustomerType() == PlanAudience.INDIVIDUAL_USER) {
            if (!Objects.equals(actor.getId(), tx.getCustomerId())) {
                log.warn("IDOR ATTEMPT: User {} attempted to access transaction {} owned by user {}",
                        actor.getId(), tx.getId(), tx.getCustomerId());
                recordSecurityAudit(actor, "ACCESS_TRANSACTION", "PAYMENT_TRANSACTION", String.valueOf(tx.getId()),
                        null, "DENIED_IDOR_ATTEMPT", "HIGH", "Transaction owned by user " + tx.getCustomerId());
                throw new TenantAccessViolationException("Access denied: You do not own this transaction");
            }
            return;
        }

        throw new TenantAccessViolationException("Access denied: Transaction ownership is unassigned or invalid");
    }

    public void assertCanAccessQuota(Authentication auth, Long billingAccountId) {
        if (billingAccountId == null) {
            throw new TenantAccessViolationException("Billing account ID cannot be null");
        }
        assertCanManageBillingAccount(auth, billingAccountId);
    }

    public void recordSecurityAudit(User actor, String action, String resourceType, String resourceId,
                                    String tenantId, String outcome, String severity, String denialReason) {
        if (securityAuditRepository == null) return;
        try {
            String auditId = "SEC-AUD-" + java.util.UUID.randomUUID();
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
                    .createdAt(java.time.LocalDateTime.now())
                    .build();
            securityAuditRepository.save(audit);
            log.warn("SECURITY AUDIT [{}]: actor={} action={} resource={}:{} outcome={} reason={}",
                    auditId, audit.getActorEmail(), action, resourceType, resourceId, outcome, denialReason);

            if (abuseDetectionEngine != null && outcome != null && (outcome.contains("DENIED") || outcome.contains("FAIL"))) {
                abuseDetectionEngine.recordCrossTenantAccessAttempt(
                        actor != null && actor.getId() != null ? String.valueOf(actor.getId()) : "anonymous",
                        actor != null ? actor.getEmail() : "anonymous",
                        tenantId,
                        actor != null && actor.getId() != null ? "user:" + actor.getId() : null,
                        resourceType,
                        resourceId,
                        "0.0.0.0"
                );
            }
        } catch (Exception ex) {
            log.error("Failed to persist security audit: {}", ex.getMessage());
        }
    }

    private void logAdminPrivilegedAccess(User admin, String action, String targetType, Long targetId) {
        log.info("PRIVILEGED AUDIT: Admin {} ({}) performed cross-tenant action {} on {} #{}",
                admin.getId(), admin.getEmail(), action, targetType, targetId);
        recordSecurityAudit(admin, action, targetType, targetId != null ? String.valueOf(targetId) : null,
                null, "ALLOWED_PRIVILEGED_ADMIN", "MEDIUM", "Admin privileged cross-tenant operation");
    }
}
