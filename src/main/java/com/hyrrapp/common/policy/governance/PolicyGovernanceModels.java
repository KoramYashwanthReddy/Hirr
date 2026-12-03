package com.hyrrapp.common.policy.governance;

import com.hyrrapp.common.policy.PolicyRegistryModels.Definition;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Immutable contracts for the policy-governance lifecycle. */
public final class PolicyGovernanceModels {
    private PolicyGovernanceModels() { }

    public enum Permission { DRAFT, REVIEW, APPROVE, PUBLISH, ACTIVATE, ROLLBACK, SUSPEND }
    public enum VersionState { DRAFT, VALIDATED, IN_REVIEW, APPROVED, REJECTED, WITHDRAWN }
    public enum ReleaseState { PUBLISHED, ACTIVE, SUPERSEDED, SUSPENDED }
    public enum ChangeRisk { METADATA_ONLY, RESTRICTING, EXPANDING, PROTECTED, UNKNOWN }

    public record Actor(String id, Long tenantId, boolean platformAdministrator, Set<Permission> permissions) {
        public Actor {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("ACTOR_REQUIRED");
            permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
        }
    }

    public record Draft(String id, Definition definition, String justification, String parentVersionId,
                        long revision, String authorId, Instant createdAt, Instant updatedAt, boolean withdrawn) { }

    public record Validation(boolean valid, String definitionDigest, List<String> findings, Instant checkedAt) {
        public Validation {
            findings = findings == null ? List.of() : List.copyOf(findings);
        }
    }

    public record PolicyVersion(String id, String policyId, long number, String parentVersionId, Definition definition,
                                String digest, ChangeRisk changeRisk, Validation validation, VersionState state,
                                String authorId, Instant createdAt) { }

    public record Approval(String versionId, String digest, String approverId, Instant approvedAt, Instant expiresAt,
                           boolean invalidated) { }

    public record Release(String id, long sequence, Long tenantId, List<String> versionIds, String manifestDigest,
                          ReleaseState state, String createdBy, Instant createdAt, String rollbackSourceId) {
        public Release {
            versionIds = List.copyOf(versionIds);
        }
    }
}
