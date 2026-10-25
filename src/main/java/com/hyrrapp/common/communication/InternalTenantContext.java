package com.hyrrapp.common.communication;

import org.springframework.util.StringUtils;

/**
 * ThreadLocal context holder for propagating and isolating tenant context
 * (company ID) across internal service boundaries.
 */
public final class InternalTenantContext {

    public static final String HEADER_TENANT_ID = "X-Tenant-ID";
    public static final String HEADER_CALLER_SERVICE = "X-Caller-Service";
    public static final String HEADER_INTERNAL_KEY = "X-Internal-Service-Key";

    private static final ThreadLocal<String> CURRENT_TENANT = new ThreadLocal<>();

    private InternalTenantContext() {
        // utility class
    }

    public static void setTenantId(String tenantId) {
        if (StringUtils.hasText(tenantId)) {
            CURRENT_TENANT.set(tenantId.trim());
        } else {
            CURRENT_TENANT.remove();
        }
    }

    public static void setTenantId(Long companyId) {
        if (companyId != null) {
            CURRENT_TENANT.set(String.valueOf(companyId));
        } else {
            CURRENT_TENANT.remove();
        }
    }

    public static String getTenantId() {
        return CURRENT_TENANT.get();
    }

    public static Long getCompanyId() {
        String tenant = CURRENT_TENANT.get();
        if (StringUtils.hasText(tenant)) {
            try {
                return Long.parseLong(tenant);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    public static void clear() {
        CURRENT_TENANT.remove();
    }
}
