package com.hyrrapp.common.contract.permissionlifecycle;

import java.util.List;

public final class PermissionLifecycleModels {
    private PermissionLifecycleModels() { }

    public enum State { DRAFT, IN_REVIEW, APPROVED, PUBLISHED, ACTIVE, SUSPENDED, DEPRECATED, RETIRED, ARCHIVED }
    public enum Protection { STANDARD, SENSITIVE, HIGH_RISK, PROTECTED }
    public enum Decision { ALLOW, DENY, BLOCKED }

    public record Policy(String contractVersion, boolean lifecycleMutationEnabled,
                         boolean activationEnabled, boolean retirementEnabled,
                         List<String> invariants, List<String> blockers) { }

    public record TransitionResult(boolean valid, State from, State to, List<String> errors) { }

    public record PermissionLifecycle(String canonicalId, String key, State state, Protection protection,
                                      boolean publishedVersionImmutable, boolean grantsAuthorization,
                                      String provenance) { }

    public record RuntimeDecision(Decision decision, String permission, State state,
                                  List<String> reasons) { }

    public record Readiness(String decision, int permissions, int protectedPermissions,
                            List<String> verifiedControls, List<String> blockers) { }
}
