package com.hyrrapp.common.contract.permission.compatibility;

import java.util.List;

public final class PermissionCompatibilityModels {
    private PermissionCompatibilityModels() { }

    public enum Classification { CANONICAL_EXACT_PENDING_REVIEW, UNMAPPED, AMBIGUOUS, CONFLICTING }

    public record CatalogEntry(String sourceCatalog, String sourceIdentifier, String proposedCanonicalKey,
                               String provenance, Classification classification, boolean adapterActive) { }

    public record Policy(String contractVersion, boolean adapterActivationEnabled, List<String> invariants,
                         List<String> blockers) { }

    public record Readiness(String decision, int catalogs, int entries, int exactPendingReview,
                            int unmapped, int ambiguous, List<String> verifiedControls, List<String> blockers) { }
}
