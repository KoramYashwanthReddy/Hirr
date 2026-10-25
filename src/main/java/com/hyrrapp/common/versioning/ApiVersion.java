package com.hyrrapp.common.versioning;

import java.lang.annotation.*;

/**
 * Declares the semantic API version and lifecycle metadata for a controller or request handler method.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ApiVersion {

    /**
     * Primary version tag (e.g. "v1", "v2").
     */
    String value() default "v1";

    /**
     * Lifecycle state of this endpoint version.
     */
    ApiLifecycleState state() default ApiLifecycleState.ACTIVE;

    /**
     * Whether this endpoint version is considered deprecated.
     */
    boolean deprecated() default false;

    /**
     * Date or version when deprecation began (e.g. "2026-10-01").
     */
    String since() default "";

    /**
     * Scheduled sunset date (e.g. "2027-06-30" or RFC-1123 format).
     */
    String sunset() default "";

    /**
     * Successor URI path or recommended replacement endpoint (e.g. "/api/v2/jobs").
     */
    String successor() default "";

    /**
     * Migration documentation URL.
     */
    String docUrl() default "https://hyrrapp.com/docs/api-governance/migration";
}
