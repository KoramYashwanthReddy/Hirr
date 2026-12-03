package com.hyrrapp.common.contract.permissionconstraint;

import java.util.List;
import java.util.Map;

public final class PermissionConstraintModels {
    private PermissionConstraintModels() { }

    public enum Decision { ALLOW, DENY, BLOCKED }

    public record Policy(String contractVersion, boolean dependencyEnforcementEnabled,
                         boolean conflictEnforcementEnabled, boolean denyEnforcementEnabled,
                         List<String> invariants, List<String> blockers) { }

    public record GraphValidation(boolean valid, List<String> cycles, List<String> errors) { }

    public record ConstraintAnalysis(Decision decision, String permission, List<String> missingDependencies,
                                     List<String> conflicts, List<String> applicableDenials,
                                     List<String> warnings) { }

    public record Readiness(String decision, int dependencies, int conflicts, int explicitDenials,
                            List<String> verifiedControls, List<String> blockers) { }

    public record ConstraintInventory(Map<String, List<String>> dependencies,
                                      Map<String, List<String>> conflicts, List<String> explicitDenials) { }
}
