package com.hyrrapp.common.contract.accessassignment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class AccessAssignmentModels {
    private AccessAssignmentModels() { }

    public enum ScopeType { PLATFORM, COMPANY }
    public enum AssignmentStatus { PENDING, ACTIVE, SUSPENDED, REVOKED, EXPIRED, INVALID, ARCHIVED }
    public enum AssignmentSource { SYSTEM_MANAGED, ADMINISTRATIVE, MEMBERSHIP, INVITATION, APPROVED_PROVISIONING, LEGACY_COMPATIBILITY, MACHINE_CONFIGURATION }
    public enum GrantEffect { ALLOW, DENY }

    public record CreateRoleAssignmentRequest(
            @NotNull @Positive Long principalId,
            @NotBlank String canonicalRole,
            @NotNull ScopeType scopeType,
            @Positive Long tenantId,
            String scopeId,
            @NotNull AssignmentSource source,
            @NotBlank @Size(max = 500) String justification,
            Instant effectiveFrom,
            Instant expiresAt) {
        /** Backward-compatible permanent assignment request. */
        public CreateRoleAssignmentRequest(Long principalId, String canonicalRole, ScopeType scopeType, Long tenantId,
                                           String scopeId, AssignmentSource source, String justification) {
            this(principalId, canonicalRole, scopeType, tenantId, scopeId, source, justification, null, null);
        }
    }

    public record CreatePermissionGrantRequest(
            @NotNull @Positive Long principalId,
            @NotBlank String canonicalPermission,
            @NotNull ScopeType scopeType,
            @Positive Long tenantId,
            String scopeId,
            @NotNull AssignmentSource source,
            @NotNull GrantEffect effect,
            @NotBlank @Size(max = 500) String justification,
            Instant effectiveFrom,
            Instant expiresAt) {
        /** Backward-compatible permanent permission request. */
        public CreatePermissionGrantRequest(Long principalId, String canonicalPermission, ScopeType scopeType, Long tenantId,
                                             String scopeId, AssignmentSource source, GrantEffect effect, String justification) {
            this(principalId, canonicalPermission, scopeType, tenantId, scopeId, source, effect, justification, null, null);
        }
    }

    public record RevokeRequest(@NotBlank @Size(max = 500) String reason,
                                @NotNull @jakarta.validation.constraints.PositiveOrZero Long expectedVersion) { }

    public record SuspendRequest(@NotBlank @Size(max = 500) String reason,
                                 @NotNull @jakarta.validation.constraints.PositiveOrZero Long expectedVersion) { }

    public record AssignmentResponse(
            Long id, Long principalId, String canonicalRole, ScopeType scopeType, Long tenantId,
            String scopeId, AssignmentSource source, AssignmentStatus status, String assignedBy,
            String justification, Instant effectiveAt, Instant expiresAt, Instant activatedAt, Instant suspendedAt,
            Instant revokedAt, Instant expiredAt, long securityRevision, long version) { }

    public record PermissionGrantResponse(
            Long id, Long principalId, String canonicalPermission, ScopeType scopeType, Long tenantId,
            String scopeId, AssignmentSource source, GrantEffect effect, AssignmentStatus status, String grantedBy,
            String justification, Instant effectiveAt, Instant expiresAt, Instant activatedAt, Instant suspendedAt,
            Instant revokedAt, Instant expiredAt, long securityRevision, long version) { }

    public record PrincipalAccessResponse(Long principalId, List<AssignmentResponse> roleAssignments,
                                          List<PermissionGrantResponse> permissionGrants) { }
}
