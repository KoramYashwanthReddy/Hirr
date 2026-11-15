package com.hyrrapp.modules.support.authorization.service;

import com.hyrrapp.modules.support.authorization.dto.*;
import com.hyrrapp.modules.support.authorization.entity.SupportPermission;

import java.util.List;

public interface SupportAuthorizationService {

    SupportAuthorizationSummaryDto getSummary();

    List<PermissionDto> getRegisteredPermissions();

    List<RolePermissionMatrixDto> getRolePermissionMatrix();

    List<ScopeDefinitionDto> getSupportedScopes();

    List<AccessDenialLogDto> getRecentAccessDenials();

    List<String> getEffectivePermissions(Long userId);

    boolean hasPermission(Long userId, String permissionId);

    boolean hasPermission(Long userId, String permissionId, String scopeType, String scopeId);

    default boolean hasPermission(Long userId, SupportPermission permission) {
        return permission != null && hasPermission(userId, permission.getPermissionId());
    }

    default boolean hasPermission(Long userId, SupportPermission permission, String scopeType, String scopeId) {
        return permission != null && hasPermission(userId, permission.getPermissionId(), scopeType, scopeId);
    }

    AuthorizationDecision evaluate(Long userId, String permissionId, String scopeType, String scopeId, String resourceType, String resourceId, String clientIp);

    default AuthorizationDecision evaluate(Long userId, SupportPermission permission, String scopeType, String scopeId, String resourceType, String resourceId, String clientIp) {
        return evaluate(userId, permission != null ? permission.getPermissionId() : null, scopeType, scopeId, resourceType, resourceId, clientIp);
    }

    AuthorizationSimulationResult simulate(AuthorizationSimulationRequest request);

    void enforce(Long userId, String permissionId, String scopeType, String scopeId);

    default void enforce(Long userId, SupportPermission permission, String scopeType, String scopeId) {
        if (permission != null) {
            enforce(userId, permission.getPermissionId(), scopeType, scopeId);
        }
    }

    void invalidateUserCache(Long userId);
}

