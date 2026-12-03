package com.hyrrapp.common.iam.accessrequest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** Immutable public contracts for Module 41.  A request is evidence for a future
 * assignment; it is never an access grant. */
public final class AccessRequestModels {
    private AccessRequestModels() { }

    public enum ItemType { ROLE, PERMISSION }
    public enum ScopeType { PLATFORM, COMPANY }
    public enum RequestStatus { DRAFT, SUBMITTED, PENDING_APPROVAL, CHANGES_REQUESTED, APPROVED, REJECTED, WITHDRAWN, CANCELLED, EXPIRED, PROVISIONING_BLOCKED, PROVISIONED, PROVISIONING_FAILED }
    public enum ItemStatus { PENDING, APPROVED, REJECTED, PROVISIONED, BLOCKED }
    public enum TaskStatus { PENDING, APPROVED, REJECTED, CHANGES_REQUESTED, CANCELLED, EXPIRED }
    public enum Decision { APPROVE, REJECT, REQUEST_CHANGES }

    public record CreateDraftRequest(
            @NotNull @Positive Long beneficiaryId,
            @NotNull ScopeType scopeType,
            @Positive Long tenantId,
            @NotBlank @Size(max = 4000) String justification,
            @NotEmpty List<@NotNull RequestItemInput> items) { }

    public record RequestItemInput(
            @NotNull ItemType itemType,
            @NotBlank @Size(max = 180) String canonicalIdentifier,
            @NotBlank @Size(max = 120) String scopeId) { }

    public record UpdateDraftRequest(
            @NotBlank @Size(max = 4000) String justification,
            @NotEmpty List<@NotNull RequestItemInput> items,
            @NotNull @PositiveOrZero Long expectedVersion) { }

    public record DecisionRequest(
            @NotNull Decision decision,
            @NotBlank @Size(max = 2000) String justification,
            @NotBlank @Size(min = 64, max = 64) String requestDigest,
            @NotNull @PositiveOrZero Long expectedVersion) { }

    public record TemporalWindowRequest(@NotNull Instant validFrom, @NotNull Instant validUntil,
                                        @NotNull @PositiveOrZero Long expectedVersion) { }

    public record TemporalWindowResponse(Long requestId, Instant validFrom, Instant validUntil,
                                         String requestDigest, long version) { }

    public record CatalogItem(ItemType itemType, String canonicalIdentifier, String label, ScopeType scopeType,
                              boolean requestable, String restriction) { }

    public record AccessRequestResponse(Long id, Long tenantId, Long requesterId, Long beneficiaryId,
                                        ScopeType scopeType, RequestStatus status, String justification,
                                        String digest, Instant submittedAt, Instant decidedAt, long version,
                                        List<RequestItemResponse> items) { }

    public record RequestItemResponse(Long id, ItemType itemType, String canonicalIdentifier, String scopeId,
                                      ItemStatus status) { }

    public record ApprovalTaskResponse(Long id, Long requestId, Long approverId, TaskStatus status,
                                       String requestDigest, Instant dueAt, Instant decidedAt, long version) { }
}
