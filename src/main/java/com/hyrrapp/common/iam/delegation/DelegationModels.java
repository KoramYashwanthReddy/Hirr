package com.hyrrapp.common.iam.delegation;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/** Public contracts for Module 42. A delegation is evidence only; it is not an authorization grant. */
public final class DelegationModels {
    private DelegationModels() { }

    /** Approval and recipient acceptance are intentionally distinct gates. */
    public enum Status { DRAFT, PENDING_APPROVAL, APPROVED_GATED, ACCEPTED_GATED, ACTIVE, SUSPENDED, CANCELLED, REVOKED, RELINQUISHED, EXPIRED, INVALIDATED }
    public enum ScopeType { COMPANY, PLATFORM }

    public record CreateRequest(@NotNull @Positive Long recipientId, @NotNull ScopeType scopeType,
                                @Positive Long tenantId, @Positive Long parentDelegationId,
                                @NotBlank @Size(max = 4000) String justification,
                                @NotEmpty @Size(max = 50) List<@NotBlank @Size(max = 180) String> permissions,
                                @NotNull @Future Instant expiresAt) { }

    public record TransitionRequest(@NotNull @PositiveOrZero Long expectedVersion,
                                    @NotBlank @Size(max = 2000) String justification) { }

    public record DelegationResponse(Long id, Long tenantId, Long delegatorId, Long recipientId,
                                     Long parentDelegationId, Long rootDelegationId, ScopeType scopeType,
                                     Status status, List<String> permissions, Instant expiresAt,
                                     String justification, long securityRevision, long version, List<String> blockers) { }

    public record Evaluation(boolean allowed, String reason, Long delegationId, long securityRevision) { }
}
