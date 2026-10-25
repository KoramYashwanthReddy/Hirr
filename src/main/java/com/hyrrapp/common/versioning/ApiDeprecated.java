package com.hyrrapp.common.versioning;

import java.lang.annotation.*;

/**
 * Marks an endpoint as deprecated, triggering automatic injection of RFC-8594 / draft-ietf-httpapi-deprecation
 * HTTP response headers (Deprecation, Sunset, Link).
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ApiDeprecated {

    /**
     * Date or release milestone when deprecation became active (e.g. "2026-10-01").
     */
    String since() default "";

    /**
     * Approved sunset timestamp or date when the endpoint will be decommissioned (e.g. "Wed, 30 Jun 2027 00:00:00 GMT" or "2027-06-30").
     */
    String sunset() default "";

    /**
     * Recommended replacement endpoint or successor path (e.g. "/api/v1/jobs").
     */
    String successor() default "";

    /**
     * URL of the migration guide and breaking-change documentation.
     */
    String docUrl() default "https://hyrrapp.com/docs/api-governance/migration";
}
