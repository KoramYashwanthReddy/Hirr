package com.hyrrapp.modules.support.authorization.entity;

import com.hyrrapp.modules.support.identity.entity.SupportRole;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Authoritative Canonical Role-to-Permission Registry for Enterprise Support Roles.
 * Implements the approved role hierarchy, fine-grained permission assignments,
 * least-privilege boundaries, and fail-closed evaluation rules specified in SRUI-05 and SRUI-08.
 */
@Component
public class SupportRolePermissionRegistry {

    private static final Map<SupportRole, Set<SupportPermission>> ROLE_PERMISSIONS = new EnumMap<>(SupportRole.class);
    private static final Map<String, Set<String>> ROLE_CODE_PERMISSIONS = new HashMap<>();

    static {
        // 1. TIER 1: SUPPORT_AGENT (15 Operational Baseline Permissions)
        Set<SupportPermission> agentPerms = EnumSet.of(
                SupportPermission.DASHBOARD_READ,
                SupportPermission.TICKET_READ,
                SupportPermission.TICKET_CREATE,
                SupportPermission.TICKET_UPDATE,
                SupportPermission.TICKET_REOPEN,
                SupportPermission.TICKET_SELF_ASSIGN,
                SupportPermission.QUEUE_READ,
                SupportPermission.WORKLOAD_SELF,
                SupportPermission.CONVERSATION_READ,
                SupportPermission.CONVERSATION_REPLY,
                SupportPermission.INTERNAL_NOTE_READ,
                SupportPermission.INTERNAL_NOTE_CREATE,
                SupportPermission.ATTACHMENT_READ,
                SupportPermission.ATTACHMENT_UPLOAD,
                SupportPermission.REPLY_MANAGE
        );
        ROLE_PERMISSIONS.put(SupportRole.SUPPORT_AGENT, Collections.unmodifiableSet(agentPerms));

        // 2. TIER 2: SUPPORT_SPECIALIST (19 Technical Escalation Permissions: Agent + 4)
        Set<SupportPermission> specialistPerms = EnumSet.copyOf(agentPerms);
        specialistPerms.addAll(EnumSet.of(
                SupportPermission.TICKET_ESCALATE,
                SupportPermission.ATTACHMENT_RESCAN,
                SupportPermission.EVIDENCE_READ,
                SupportPermission.AUDIT_READ
        ));
        ROLE_PERMISSIONS.put(SupportRole.SUPPORT_SPECIALIST, Collections.unmodifiableSet(specialistPerms));

        // 2.5 TIER 2.5: SUPPORT_LEAD (21 Team & Queue Oversight Permissions: Specialist + 2)
        Set<SupportPermission> leadPerms = EnumSet.copyOf(specialistPerms);
        leadPerms.addAll(EnumSet.of(
                SupportPermission.TICKET_ASSIGN,
                SupportPermission.WORKLOAD_READ
        ));
        ROLE_PERMISSIONS.put(SupportRole.SUPPORT_LEAD, Collections.unmodifiableSet(leadPerms));

        // 3. TIER 3: SUPPORT_MANAGER (26 Management & Operational Governance Permissions: Lead + 5)
        Set<SupportPermission> managerPerms = EnumSet.copyOf(leadPerms);
        managerPerms.addAll(EnumSet.of(
                SupportPermission.TICKET_CLOSE,
                SupportPermission.WORKLOAD_MANAGE,
                SupportPermission.RETENTION_MANAGE,
                SupportPermission.IDENTITY_READ,
                SupportPermission.AUTHORIZATION_READ
        ));
        ROLE_PERMISSIONS.put(SupportRole.SUPPORT_MANAGER, Collections.unmodifiableSet(managerPerms));

        // 4. TIER 4: SUPPORT_ADMIN (29 Complete Administrative Permissions: Manager + 3)
        Set<SupportPermission> adminPerms = EnumSet.copyOf(managerPerms);
        adminPerms.addAll(EnumSet.of(
                SupportPermission.QUEUE_MANAGE,
                SupportPermission.IDENTITY_MANAGE,
                SupportPermission.AUTHORIZATION_MANAGE
        ));
        ROLE_PERMISSIONS.put(SupportRole.SUPPORT_ADMIN, Collections.unmodifiableSet(adminPerms));

        // 5. COMPLIANCE: SUPPORT_AUDITOR (11 Read-Only Compliance Permissions; Strictly 0 Mutations)
        Set<SupportPermission> auditorPerms = EnumSet.of(
                SupportPermission.DASHBOARD_READ,
                SupportPermission.TICKET_READ,
                SupportPermission.QUEUE_READ,
                SupportPermission.WORKLOAD_READ,
                SupportPermission.CONVERSATION_READ,
                SupportPermission.INTERNAL_NOTE_READ,
                SupportPermission.ATTACHMENT_READ,
                SupportPermission.EVIDENCE_READ,
                SupportPermission.IDENTITY_READ,
                SupportPermission.AUTHORIZATION_READ,
                SupportPermission.AUDIT_READ
        );
        ROLE_PERMISSIONS.put(SupportRole.SUPPORT_AUDITOR, Collections.unmodifiableSet(auditorPerms));
        ROLE_PERMISSIONS.put(SupportRole.SUPPORT_QUALITY_AUDITOR, Collections.unmodifiableSet(auditorPerms));

        // Aliases and Specialized Role Mappings
        ROLE_PERMISSIONS.put(SupportRole.SUPPORT_TEAM_LEAD, Collections.unmodifiableSet(leadPerms));
        ROLE_PERMISSIONS.put(SupportRole.TECHNICAL_SUPPORT_SPECIALIST, Collections.unmodifiableSet(specialistPerms));
        ROLE_PERMISSIONS.put(SupportRole.BILLING_SUPPORT_SPECIALIST, Collections.unmodifiableSet(specialistPerms));
        ROLE_PERMISSIONS.put(SupportRole.TRUST_SAFETY_SPECIALIST, Collections.unmodifiableSet(specialistPerms));
        ROLE_PERMISSIONS.put(SupportRole.ESCALATION_MANAGER, Collections.unmodifiableSet(managerPerms));
        ROLE_PERMISSIONS.put(SupportRole.CUSTOMER_SUCCESS_MANAGER, Collections.unmodifiableSet(leadPerms));

        // Populate String-indexed map for fast lookup across both SupportRole and platform roles
        for (Map.Entry<SupportRole, Set<SupportPermission>> entry : ROLE_PERMISSIONS.entrySet()) {
            Set<String> idSet = entry.getValue().stream()
                    .map(SupportPermission::getPermissionId)
                    .collect(Collectors.toUnmodifiableSet());
            ROLE_CODE_PERMISSIONS.put(entry.getKey().name(), idSet);
            ROLE_CODE_PERMISSIONS.put("ROLE_" + entry.getKey().name(), idSet);
        }

        // Platform Administrators inherit full administrative support permissions
        Set<String> fullSupportIds = Arrays.stream(SupportPermission.values())
                .map(SupportPermission::getPermissionId)
                .collect(Collectors.toUnmodifiableSet());
        ROLE_CODE_PERMISSIONS.put("ADMIN", fullSupportIds);
        ROLE_CODE_PERMISSIONS.put("ROLE_ADMIN", fullSupportIds);
        ROLE_CODE_PERMISSIONS.put("SUPER_ADMIN", fullSupportIds);
        ROLE_CODE_PERMISSIONS.put("ROLE_SUPER_ADMIN", fullSupportIds);
    }

    public static Set<SupportPermission> getPermissionsForRole(SupportRole role) {
        if (role == null) {
            return Collections.emptySet();
        }
        return ROLE_PERMISSIONS.getOrDefault(role, Collections.emptySet());
    }

    public static Set<SupportPermission> getPermissionsForRole(String roleCode) {
        if (roleCode == null) {
            return Collections.emptySet();
        }
        String normalized = roleCode.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("ROLE_")) {
            normalized = normalized.substring(5);
        }
        try {
            SupportRole role = SupportRole.valueOf(normalized);
            return getPermissionsForRole(role);
        } catch (IllegalArgumentException ignored) {
            // Check platform administrative roles
            if ("ADMIN".equals(normalized) || "SUPER_ADMIN".equals(normalized)) {
                return EnumSet.allOf(SupportPermission.class);
            }
            return Collections.emptySet();
        }
    }

    public static Set<String> getPermissionIdsForRole(SupportRole role) {
        if (role == null) {
            return Collections.emptySet();
        }
        return ROLE_CODE_PERMISSIONS.getOrDefault(role.name(), Collections.emptySet());
    }

    public static Set<String> getPermissionIdsForRole(String roleCode) {
        if (roleCode == null) {
            return Collections.emptySet();
        }
        String normalized = roleCode.trim().toUpperCase(Locale.ROOT);
        return ROLE_CODE_PERMISSIONS.getOrDefault(normalized, Collections.emptySet());
    }

    public static boolean roleHasPermission(SupportRole role, SupportPermission permission) {
        if (role == null || permission == null) {
            return false;
        }
        Set<SupportPermission> perms = ROLE_PERMISSIONS.get(role);
        return perms != null && perms.contains(permission);
    }

    public static boolean roleHasPermission(String roleCode, String permissionId) {
        if (roleCode == null || permissionId == null) {
            return false;
        }
        String normalizedRole = roleCode.trim().toUpperCase(Locale.ROOT);
        Set<String> perms = ROLE_CODE_PERMISSIONS.get(normalizedRole);
        if (perms != null && perms.contains(permissionId.trim().toLowerCase(Locale.ROOT))) {
            return true;
        }
        // Also try without ROLE_ prefix
        if (normalizedRole.startsWith("ROLE_")) {
            perms = ROLE_CODE_PERMISSIONS.get(normalizedRole.substring(5));
            return perms != null && perms.contains(permissionId.trim().toLowerCase(Locale.ROOT));
        }
        return false;
    }

    public static Set<SupportPermission> getEffectivePermissions(Collection<?> roles) {
        if (roles == null || roles.isEmpty()) {
            return Collections.emptySet();
        }
        Set<SupportPermission> effective = EnumSet.noneOf(SupportPermission.class);
        for (Object r : roles) {
            if (r instanceof SupportRole sr) {
                effective.addAll(getPermissionsForRole(sr));
            } else if (r != null) {
                effective.addAll(getPermissionsForRole(r.toString()));
            }
        }
        return Collections.unmodifiableSet(effective);
    }

    public static Set<String> getEffectivePermissionIds(Collection<?> roles) {
        if (roles == null || roles.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> effective = new HashSet<>();
        for (Object r : roles) {
            if (r instanceof SupportRole sr) {
                effective.addAll(getPermissionIdsForRole(sr));
            } else if (r != null) {
                effective.addAll(getPermissionIdsForRole(r.toString()));
            }
        }
        return Collections.unmodifiableSet(effective);
    }

    public static boolean isPermissionRegistered(String permissionId) {
        return SupportPermission.isValidPermissionId(permissionId);
    }

    public static Optional<SupportPermission> findPermission(String permissionId) {
        return SupportPermission.fromPermissionId(permissionId);
    }

    public static Map<SupportRole, Set<SupportPermission>> getRolePermissionMatrix() {
        return Collections.unmodifiableMap(ROLE_PERMISSIONS);
    }

    public static Map<String, Set<String>> getRolePermissionIdMatrix() {
        return Collections.unmodifiableMap(ROLE_CODE_PERMISSIONS);
    }
}

