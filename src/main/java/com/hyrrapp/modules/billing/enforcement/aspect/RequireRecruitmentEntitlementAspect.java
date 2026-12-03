package com.hyrrapp.modules.billing.enforcement.aspect;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;
import com.hyrrapp.modules.billing.enforcement.dto.EnforcementDecisionDto;
import com.hyrrapp.modules.billing.enforcement.dto.QuotaCommitRequest;
import com.hyrrapp.modules.billing.enforcement.dto.QuotaReleaseRequest;
import com.hyrrapp.modules.billing.enforcement.dto.QuotaReservationRequest;
import com.hyrrapp.modules.billing.enforcement.dto.QuotaReservationResult;
import com.hyrrapp.modules.billing.enforcement.exception.RecruitmentEntitlementDeniedException;
import com.hyrrapp.modules.billing.enforcement.exception.RecruitmentQuotaExceededException;
import com.hyrrapp.modules.billing.enforcement.service.RecruitmentEntitlementEnforcementService;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.UUID;

@Slf4j
@Aspect
@Component
@Order(90) // Executes before transactional boundaries
@RequiredArgsConstructor
public class RequireRecruitmentEntitlementAspect {

    private final EntitlementSecurityEvaluator entitlementSecurityEvaluator;
    private final CompanyMemberRepository companyMemberRepository;
    private final RecruitmentEntitlementEnforcementService enforcementService;

    @Around("@annotation(requireEntitlement) || @within(requireEntitlement)")
    public Object enforceRecruitmentEntitlement(ProceedingJoinPoint joinPoint, RequireRecruitmentEntitlement requireEntitlement) throws Throwable {
        if (requireEntitlement == null) {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            requireEntitlement = method.getAnnotation(RequireRecruitmentEntitlement.class);
            if (requireEntitlement == null) {
                requireEntitlement = joinPoint.getTarget().getClass().getAnnotation(RequireRecruitmentEntitlement.class);
            }
        }

        if (requireEntitlement == null) {
            return joinPoint.proceed();
        }

        String featureKey = requireEntitlement.value();
        String companyIdParam = requireEntitlement.companyIdParam();
        long units = requireEntitlement.units();
        boolean autoReserve = requireEntitlement.autoReserve();

        // Tier 1: Identity Authentication
        User caller = entitlementSecurityEvaluator.resolveCurrentUser();
        if (caller == null) {
            throw new UnauthorizedException("Authentication required to access recruitment capabilities");
        }

        // Resolve Target Company ID
        Long targetCompanyId = resolveCompanyId(joinPoint, companyIdParam);
        if (targetCompanyId == null) {
            targetCompanyId = com.hyrrapp.common.tenant.TenantContextHolder.getTenantId();
        }
        if (targetCompanyId == null) {
            targetCompanyId = com.hyrrapp.common.communication.InternalTenantContext.getCompanyId();
        }
        if (targetCompanyId == null) {
            // Try resolving through user's active membership
            targetCompanyId = resolveUserCompanyId(caller);
        }

        if (targetCompanyId == null) {
            throw new AccessDeniedException("Access denied: Target company could not be resolved from request");
        }

        boolean isPlatformAdmin = caller.getRole() == Role.ADMIN || caller.getRole() == Role.SYSTEM_ADMIN || caller.getRole() == Role.SUPER_ADMIN;

        // Tier 2 & 3: Role Permissions & Tenant Isolation
        if (!isPlatformAdmin) {
            boolean isAuthorizedRecruitmentRole = caller.getRole() == Role.RECRUITER
                    || caller.getRole() == Role.COMPANY_ADMIN
                    || caller.getRole() == Role.COMPANY_OWNER
                    || caller.getRole() == Role.HIRING_MANAGER
                    || caller.getRole() == Role.INTERVIEWER;

            boolean hasActiveMembership = companyMemberRepository.findByCompanyIdAndUserId(targetCompanyId, caller.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .isPresent();

            if (!isAuthorizedRecruitmentRole && !hasActiveMembership) {
                log.warn("RBAC check failed for user {} with role {} attempting feature {}",
                        caller.getId(), caller.getRole(), featureKey);
                throw new AccessDeniedException("Access denied: You do not have the required role to access recruitment features");
            }

            if (!hasActiveMembership) {
                log.warn("Tenant isolation violation: User {} does not have active membership in company {}",
                        caller.getId(), targetCompanyId);
                throw new AccessDeniedException("Access denied: Caller does not belong to target company");
            }
        }

        // Tier 4: Entitlement & Quota Evaluation
        String correlationId = UUID.randomUUID().toString();
        EnforcementDecisionDto decision = enforcementService.checkEntitlement(targetCompanyId, featureKey, units, correlationId);

        if (!decision.isAllowed()) {
            if ("QUOTA_EXCEEDED".equals(decision.getReasonCode())) {
                throw new RecruitmentQuotaExceededException(
                        targetCompanyId,
                        featureKey,
                        null,
                        decision.getUnitsRemaining(),
                        units,
                        decision.getReasonMessage()
                );
            }
            throw new RecruitmentEntitlementDeniedException(
                    targetCompanyId,
                    featureKey,
                    decision.getReasonCode(),
                    decision.getReasonMessage()
            );
        }

        // Auto-reservation lifecycle if requested
        if (autoReserve) {
            String idempotencyKey = UUID.randomUUID().toString();
            QuotaReservationResult reservation = enforcementService.reserveQuota(
                    QuotaReservationRequest.builder()
                            .companyId(targetCompanyId)
                            .featureKey(featureKey)
                            .quantity(units)
                            .idempotencyKey(idempotencyKey)
                            .build()
            );

            try {
                Object result = joinPoint.proceed();
                enforcementService.commitReservation(
                        QuotaCommitRequest.builder()
                                .reservationId(reservation.getReservationId())
                                .companyId(targetCompanyId)
                                .idempotencyKey(UUID.randomUUID().toString())
                                .reason("Aspect auto-commit")
                                .build()
                );
                return result;
            } catch (Throwable ex) {
                try {
                    enforcementService.releaseReservation(
                            QuotaReleaseRequest.builder()
                                    .reservationId(reservation.getReservationId())
                                    .companyId(targetCompanyId)
                                    .reason("Aspect auto-release on exception: " + ex.getClass().getSimpleName())
                                    .build()
                    );
                } catch (Exception releaseEx) {
                    log.error("Failed to release reservation {} during exception handling", reservation.getReservationId(), releaseEx);
                }
                throw ex;
            }
        }

        return joinPoint.proceed();
    }

    private Long resolveCompanyId(ProceedingJoinPoint joinPoint, String paramName) {
        String targetName = (paramName != null && !paramName.isBlank()) ? paramName : "companyId";
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        Parameter[] parameters = method.getParameters();
        Object[] args = joinPoint.getArgs();

        // 1. Check exact name match first
        for (int i = 0; i < parameters.length; i++) {
            if (targetName.equalsIgnoreCase(parameters[i].getName())) {
                Long val = extractLong(args[i]);
                if (val != null) return val;
            }
        }

        // 2. Check conventional parameter names
        for (int i = 0; i < parameters.length; i++) {
            String pName = parameters[i].getName().toLowerCase();
            if (pName.contains("companyid") || pName.contains("tenantid") || pName.equals("company") || pName.equals("tenant")) {
                Long val = extractLong(args[i]);
                if (val != null) return val;
            }
        }

        // 3. Check if any argument is an object with getCompanyId() or getTenantId()
        for (Object arg : args) {
            if (arg != null && !(arg instanceof Number) && !(arg instanceof String) && !(arg instanceof Boolean)) {
                try {
                    Method getter = null;
                    try {
                        getter = arg.getClass().getMethod("getCompanyId");
                    } catch (NoSuchMethodException ignored) {
                        try {
                            getter = arg.getClass().getMethod("getTenantId");
                        } catch (NoSuchMethodException ignored2) {}
                    }
                    if (getter != null) {
                        Object val = getter.invoke(arg);
                        Long parsed = extractLong(val);
                        if (parsed != null) return parsed;
                    }
                } catch (Exception ignored) {}
            }
        }

        return null;
    }

    private Long extractLong(Object obj) {
        if (obj instanceof Long l) return l;
        if (obj instanceof Number n) return n.longValue();
        if (obj instanceof String s) {
            try {
                return Long.parseLong(s);
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private Long resolveUserCompanyId(User user) {
        return companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .map(m -> m.getCompany().getId())
                .findFirst()
                .orElse(null);
    }
}

