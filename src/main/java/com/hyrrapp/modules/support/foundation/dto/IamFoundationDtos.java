package com.hyrrapp.modules.support.foundation.dto;

import java.time.Instant;
import java.util.List;

public final class IamFoundationDtos {

    private IamFoundationDtos() {
    }

    public record Baseline(
            String applicationName,
            String applicationVersion,
            String gitBranch,
            String gitCommit,
            String runtimeProfile,
            List<String> activeProfiles,
            String architecture,
            String databaseMigrationBaseline,
            Instant capturedAt,
            String verificationStatus) {
    }

    public record ServiceObservation(
            String serviceId,
            String displayName,
            String ownership,
            String deploymentProfile,
            String observationStatus,
            String authenticationMechanism,
            String authorizationMechanism,
            String tenantPropagation,
            String databaseOwnership,
            boolean configuredInCurrentRuntime,
            String verificationStatus) {
    }

    public record AuthorityObservation(
            String authorityId,
            String authorityType,
            String owner,
            String source,
            String scope,
            String verificationStatus,
            String conflictCode,
            String notes) {
        public AuthorityObservation(String authorityId, String authorityType, String owner, String source,
                                    String scope, String verificationStatus, String notes) {
            this(authorityId, authorityType, owner, source, scope, verificationStatus, null, notes);
        }
    }

    public record Evidence(
            String evidenceId,
            String evidenceType,
            String subjectType,
            String subjectId,
            String verificationStatus,
            String source,
            String sanitizedSummary,
            String detailsJson,
            String verifiedBy,
            Instant verifiedAt) {
    }

    public record FoundationSummary(
            Baseline baseline,
            List<ServiceObservation> services,
            List<AuthorityObservation> authorities,
            List<String> conflicts,
            String readiness,
            String readinessReason,
            Instant evaluatedAt,
            long persistedEvidenceCount) {
    }

    public record VerificationRequest(String requestedByReason) {
    }
}
