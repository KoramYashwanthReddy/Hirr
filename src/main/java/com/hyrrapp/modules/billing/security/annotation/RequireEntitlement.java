package com.hyrrapp.modules.billing.security.annotation;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.company.entity.CompanyRole;

import java.lang.annotation.*;

/**
 * Declarative method security annotation to enforce subscription feature entitlements
 * and 4-tier access evaluation (Identity, Role RBAC, Resource Authorization, Subscription Entitlement).
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireEntitlement {

    /**
     * The canonical feature code (e.g., "AI_RESUME_INSIGHTS", "CANDIDATE_SEARCH", "CAREER_COACH").
     */
    String value();

    /**
     * Expected audience: INDIVIDUAL_USER (candidate) or COMPANY (organization).
     */
    PlanAudience audience() default PlanAudience.INDIVIDUAL_USER;

    /**
     * Optional method parameter name containing the companyId when audience is COMPANY.
     * Default is empty (falls back to active company context or user's active membership).
     */
    String companyIdParam() default "";

    /**
     * Optional required global roles (e.g., Role.RECRUITER, Role.COMPANY_ADMIN).
     * If specified, the caller must possess at least one of these roles in addition to subscription entitlement.
     */
    Role[] requiredRoles() default {};

    /**
     * Optional required company-scoped roles (e.g., CompanyRole.RECRUITER, CompanyRole.COMPANY_ADMIN).
     * If specified, the caller's active membership in the target company must have one of these roles.
     */
    CompanyRole[] requiredCompanyRoles() default {};

    /**
     * Optional method parameter name containing the target resource's owner userId.
     * Enforces personal resource ownership (e.g., user can only access own profile analysis).
     */
    String resourceOwnerParam() default "";
}
