package com.hyrrapp.modules.billing.security.aspect;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.billing.security.annotation.RequireEntitlement;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.UUID;

/**
 * Aspect that intercepts methods annotated with {@link RequireEntitlement} and enforces the
 * authoritative 4-tier security sequence:
 * 1. Identity authentication
 * 2. Role permissions (RBAC)
 * 3. Resource authorization (Tenant isolation / Resource ownership)
 * 4. Subscription entitlement
 */
@Slf4j
@Aspect
@Component
@Order(100)
@RequiredArgsConstructor
public class RequireEntitlementAspect {

    private final EntitlementSecurityEvaluator entitlementSecurityEvaluator;
    private final FeatureEntitlementMatrixService featureEntitlementMatrixService;

    @Autowired(required = false)
    private BillingSecurityAuditService auditService;

    @Around("@annotation(requireEntitlement) || @within(requireEntitlement)")
    public Object enforceEntitlement(ProceedingJoinPoint joinPoint, RequireEntitlement requireEntitlement) throws Throwable {
        if (requireEntitlement == null) {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            requireEntitlement = method.getAnnotation(RequireEntitlement.class);
            if (requireEntitlement == null) {
                requireEntitlement = joinPoint.getTarget().getClass().getAnnotation(RequireEntitlement.class);
            }
        }

        if (requireEntitlement != null) {
            String featureCode = requireEntitlement.value();
            PlanAudience audience = requireEntitlement.audience();
            String companyIdParam = requireEntitlement.companyIdParam();
            String ownerParam = requireEntitlement.resourceOwnerParam();
            Role[] requiredRoles = requireEntitlement.requiredRoles();
            CompanyRole[] requiredCompanyRoles = requireEntitlement.requiredCompanyRoles();

            Long targetCompanyId = null;
            if (!companyIdParam.isBlank()) {
                targetCompanyId = resolveLongParamFromArgs(joinPoint, companyIdParam);
            }

            Long targetOwnerId = null;
            if (!ownerParam.isBlank()) {
                targetOwnerId = resolveLongParamFromArgs(joinPoint, ownerParam);
            }

            User caller = entitlementSecurityEvaluator.resolveCurrentUser();

            // Evaluate via 4-tier matrix service
            FeatureAccessEvaluationDto decision = featureEntitlementMatrixService.evaluateAccess(
                    caller,
                    featureCode,
                    targetCompanyId,
                    targetOwnerId,
                    null
            );

            // Additional explicit role check if specified on the annotation
            if (requiredRoles.length > 0) {
                boolean hasRequiredRole = Arrays.asList(requiredRoles).contains(caller.getRole());
                if (!hasRequiredRole && caller.getRole() != Role.ADMIN && caller.getRole() != Role.SYSTEM_ADMIN && caller.getRole() != Role.SUPER_ADMIN) {
                    log.warn("RBAC check failed on annotation: User {} has role {}, required one of {}",
                            caller.getId(), caller.getRole(), Arrays.toString(requiredRoles));
                    throw new AccessDeniedException("Access denied: You do not have the required role to perform this action");
                }
            }

            if (!decision.isOverallAllowed()) {
                recordSecurityDenialAudit(caller, featureCode, decision, targetCompanyId, targetOwnerId);
                if (!decision.isIdentityAuthenticated() || !decision.isIdentityEnabled()) {
                    throw new UnauthorizedException(decision.getDenialReason());
                }
                if (!decision.isRolePermissionGranted() || !decision.isResourceAuthorizationGranted()) {
                    throw new AccessDeniedException(decision.getDenialReason());
                }
                if (!decision.isSubscriptionEntitlementGranted()) {
                    throw new FeatureNotEntitledException(
                            featureCode,
                            null,
                            decision.getDenialReason() != null ? decision.getDenialReason()
                                    : "Access denied: Feature '" + featureCode + "' requires a Pro or Premium subscription."
                    );
                }
                if (!decision.isUsageLimitCompliant()) {
                    throw new UsageLimitExceededException(
                            featureCode,
                            0,
                            0,
                            decision.getDenialReason()
                    );
                }
            }
        }

        return joinPoint.proceed();
    }

    private void recordSecurityDenialAudit(User caller, String featureCode, FeatureAccessEvaluationDto decision, Long targetCompanyId, Long targetOwnerId) {
        if (auditService == null || caller == null) return;
        try {
            String action = !decision.isRolePermissionGranted() ? "RBAC_CHECK_FAILED"
                    : (!decision.isResourceAuthorizationGranted() ? "CROSS_TENANT_ACCESS_DENIED"
                    : (!decision.isSubscriptionEntitlementGranted() ? "FEATURE_ENTITLEMENT_DENIED"
                    : "USAGE_LIMIT_EXCEEDED"));
            String severity = "CROSS_TENANT_ACCESS_DENIED".equals(action) ? "HIGH" : "MEDIUM";
            String targetEntityId = targetCompanyId != null ? "Company:" + targetCompanyId
                    : (targetOwnerId != null ? "User:" + targetOwnerId : "Self:" + caller.getId());

            auditService.recordAuditEvent(
                    caller.getEmail(),
                    caller.getRole() != null ? caller.getRole().name() : "USER",
                    action,
                    "PREMIUM_FEATURE:" + featureCode,
                    targetEntityId,
                    "DENIED",
                    severity,
                    decision.getDenialReason(),
                    decision.getDenialReason(),
                    null,
                    UUID.randomUUID().toString(),
                    "{\"featureCode\":\"" + featureCode + "\"}"
            );
        } catch (Exception ex) {
            log.debug("Failed to record security denial audit: {}", ex.getMessage());
        }
    }

    private Long resolveLongParamFromArgs(ProceedingJoinPoint joinPoint, String paramName) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String[] paramNames = signature.getParameterNames();
        Object[] args = joinPoint.getArgs();

        if (paramNames != null && args != null) {
            for (int i = 0; i < paramNames.length; i++) {
                if (paramName.equalsIgnoreCase(paramNames[i]) && args[i] instanceof Number number) {
                    return number.longValue();
                }
            }
        }
        return null;
    }
}

