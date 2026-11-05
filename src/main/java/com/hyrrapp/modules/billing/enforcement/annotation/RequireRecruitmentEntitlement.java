package com.hyrrapp.modules.billing.enforcement.annotation;

import java.lang.annotation.*;

@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireRecruitmentEntitlement {

    /**
     * Canonical feature key (e.g., "APPLICATION_PIPELINE", "INTERVIEW_SCHEDULING").
     */
    String value();

    /**
     * Optional method parameter name containing the companyId.
     * If blank, defaults to inspecting parameters named "companyId", or the caller's active company membership.
     */
    String companyIdParam() default "companyId";

    /**
     * Number of quota units requested for metered features (default 1).
     */
    long units() default 1L;

    /**
     * If true, the aspect automatically reserves quota before method execution and
     * commits upon successful return, or releases upon exception.
     */
    boolean autoReserve() default false;
}

