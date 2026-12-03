package com.hyrrapp.common.contract.iam;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Versioned, non-authoritative security vocabulary shared by future IAM consumers. */
public final class CanonicalSecurityContracts {
    public static final String CURRENT_VERSION = "1.0";
    private CanonicalSecurityContracts() { }

    public enum IdentityType { HUMAN, SERVICE, MACHINE, SYSTEM_PROCESS, EXTERNAL_IDENTITY }
    public enum IdentityStatus { PENDING, ACTIVE, SUSPENDED, DISABLED, LOCKED, DEACTIVATED, DELETED }
    public enum ContextType { PLATFORM, TENANT, WORKSPACE, SELF, SERVICE }
    public enum TrustLevel { VERIFIED, DERIVED, UNTRUSTED }
    public enum DecisionOutcome { ALLOW, DENY, INDETERMINATE, NOT_APPLICABLE }

    public record ContractVersion(@NotBlank @Pattern(regexp = "\\d+\\.\\d+") String version,
                                  @NotBlank String schema,
                                  @NotBlank String compatibility) { }

    public record IdentityRef(@NotBlank @Size(max = 160) String namespace,
                              @NotBlank @Size(max = 240) String value,
                              @NotNull IdentityType type,
                              @NotNull IdentityStatus status) { }

    public record Principal(IdentityRef identity, @NotBlank String authenticationMethod,
                            Instant authenticatedAt, @Size(max = 160) String sessionReference,
                            @Size(max = 160) String issuerReference, @NotBlank String contextVersion) { }

    public record TenantRef(@NotBlank @Size(max = 160) String tenantId,
                            @NotBlank String tenantType, @Size(max = 160) String organizationId,
                            @NotBlank String validationStatus, @NotNull TrustLevel trustLevel) { }

    public record MembershipRef(@NotBlank String membershipId, @NotBlank String identityId,
                                @NotBlank String tenantId, @NotBlank String status,
                                String membershipVersion) { }

    public record RoleRef(@NotBlank String namespace, @NotBlank String code,
                          @NotBlank String category, @NotBlank String scopeType) { }

    public record PermissionRef(@NotBlank String namespace, @NotBlank String code,
                                @NotBlank String action, @NotBlank String resourceType) { }

    public record ScopeRef(@NotBlank String scopeType, @NotBlank String scopeId,
                           @NotNull ContextType contextType, @NotNull TrustLevel trustLevel) { }

    public record ResourceRef(@NotBlank String resourceType, @NotBlank String resourceId,
                              String tenantId, String ownerIdentityId, String relationship) { }

    public record AuthorizationRequest(@NotBlank String requestId, @NotNull Principal actor,
                                       Principal subject, @NotBlank String action,
                                       @NotNull ResourceRef resource, @NotNull ScopeRef scope,
                                       @Size(max = 100) List<String> requestedPermissions,
                                       @Size(max = 50) Map<String, String> attributes,
                                       @NotBlank String contractVersion) { }

    public record AuthorizationDecision(@NotBlank String decisionId, @NotNull DecisionOutcome outcome,
                                        @NotBlank String authorityReference, @NotBlank String reasonCode,
                                        @NotBlank String contractVersion, Instant expiresAt,
                                        @Size(max = 50) List<String> obligations) { }

    public record SecurityContext(Principal principal, TenantRef tenant, MembershipRef membership,
                                  ScopeRef scope, @NotBlank String propagationId,
                                  @NotBlank String contractVersion) { }

    public record ValidationResult(boolean valid, String contractVersion, List<String> errors,
                                   List<String> warnings, String status) { }
}
