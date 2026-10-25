package com.hyrrapp.common.tenant;

import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.exception.UnauthorizedException;
import org.springframework.util.StringUtils;

/**
 * ThreadLocal holder for verified tenant context.
 * Coordinates with InternalTenantContext to ensure automatic cross-service propagation
 * via internal HTTP clients while maintaining complete isolation between request threads.
 */
public final class TenantContextHolder {

    private static final ThreadLocal<TenantContextDescriptor> CURRENT_DESCRIPTOR = new ThreadLocal<>();

    private TenantContextHolder() {
        // utility class
    }

    public static void setContext(TenantContextDescriptor descriptor) {
        if (descriptor != null && descriptor.getTenantId() != null) {
            CURRENT_DESCRIPTOR.set(descriptor);
            InternalTenantContext.setTenantId(descriptor.getTenantId());
        } else {
            clear();
        }
    }

    public static TenantContextDescriptor getContext() {
        return CURRENT_DESCRIPTOR.get();
    }

    public static Long getTenantId() {
        TenantContextDescriptor descriptor = CURRENT_DESCRIPTOR.get();
        if (descriptor != null && descriptor.getTenantId() != null) {
            return descriptor.getTenantId();
        }
        return InternalTenantContext.getCompanyId();
    }

    public static Long getRequiredTenantId() {
        Long tenantId = getTenantId();
        if (tenantId == null) {
            throw new UnauthorizedException("A verified tenant context is required for this operation");
        }
        return tenantId;
    }

    public static boolean isGlobalAdmin() {
        TenantContextDescriptor descriptor = CURRENT_DESCRIPTOR.get();
        return descriptor != null && descriptor.isGlobalAdmin();
    }

    public static boolean hasTenantRole(com.hyrrapp.modules.company.entity.CompanyRole... allowedRoles) {
        TenantContextDescriptor descriptor = CURRENT_DESCRIPTOR.get();
        if (descriptor == null) return false;
        if (descriptor.isGlobalAdmin()) return true;
        if (descriptor.getTenantRole() == null || allowedRoles == null || allowedRoles.length == 0) return false;
        for (com.hyrrapp.modules.company.entity.CompanyRole role : allowedRoles) {
            if (descriptor.getTenantRole() == role) return true;
        }
        return false;
    }

    public static void clear() {
        CURRENT_DESCRIPTOR.remove();
        InternalTenantContext.clear();
    }
}
