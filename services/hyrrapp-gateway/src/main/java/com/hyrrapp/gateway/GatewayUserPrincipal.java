package com.hyrrapp.gateway;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Authenticated user principal extracted strictly from validated JWT claims at the API Gateway edge.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GatewayUserPrincipal {

    private Long userId;
    private String username;
    private String role;
    @Builder.Default
    private List<String> roles = new ArrayList<>();
    private String tenantId;
    private String firstName;
    private String lastName;

    public boolean hasAnyRole(List<String> requiredRoles) {
        if (requiredRoles == null || requiredRoles.isEmpty()) {
            return true;
        }
        for (String req : requiredRoles) {
            String normReq = normalizeRole(req);
            if (role != null && normalizeRole(role).equalsIgnoreCase(normReq)) {
                return true;
            }
            if (roles != null) {
                for (String r : roles) {
                    if (r != null && normalizeRole(r).equalsIgnoreCase(normReq)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private String normalizeRole(String r) {
        if (r == null) {
            return "";
        }
        String trimmed = r.trim();
        if (trimmed.toUpperCase(java.util.Locale.ROOT).startsWith("ROLE_")) {
            return trimmed.substring(5);
        }
        return trimmed;
    }
}
