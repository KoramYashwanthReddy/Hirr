package com.hyrrapp.common.contract.permissionlifecycle;

import com.hyrrapp.common.contract.permission.PermissionIdentifierNormalizer;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PermissionLifecycleService {
    private final PermissionRegistryService registry;
    private final PermissionIdentifierNormalizer normalizer;

    public PermissionLifecycleModels.Policy policy() {
        return new PermissionLifecycleModels.Policy("1.0", false, false, false,
                List.of("permission identities are immutable", "published versions are immutable",
                        "draft metadata never authorizes", "retired permissions fail closed",
                        "protection cannot be downgraded by this layer"),
                List.of("Module 19 is NO-GO", "no lifecycle authority or approval store",
                        "no version history persistence", "no verified usage/impact inventory"));
    }

    public List<PermissionLifecycleModels.PermissionLifecycle> inventory() {
        return registry.definitions().stream().map(definition -> new PermissionLifecycleModels.PermissionLifecycle(
                definition.canonicalId(), definition.key(), PermissionLifecycleModels.State.DRAFT,
                protection(definition.key()), false, false, definition.provenance())).toList();
    }

    public PermissionLifecycleModels.Readiness readiness() {
        List<PermissionLifecycleModels.PermissionLifecycle> all = inventory();
        return new PermissionLifecycleModels.Readiness("NO_GO", all.size(),
                (int) all.stream().filter(item -> item.protection() != PermissionLifecycleModels.Protection.STANDARD).count(),
                List.of("lifecycle states are non-authorizing in the projection", "retired/suspended decisions fail closed",
                        "no mutation endpoint is exposed"), policy().blockers());
    }

    public PermissionLifecycleModels.TransitionResult validateTransition(PermissionLifecycleModels.State from,
                                                                          PermissionLifecycleModels.State to) {
        if (from == null || to == null) return new PermissionLifecycleModels.TransitionResult(false, from, to, List.of("Lifecycle states are required"));
        if (from == to) return new PermissionLifecycleModels.TransitionResult(true, from, to, List.of());
        if (from == PermissionLifecycleModels.State.RETIRED || from == PermissionLifecycleModels.State.ARCHIVED) {
            return invalid(from, to, "Retired and archived permissions cannot be reactivated or rewritten");
        }
        boolean valid = switch (from) {
            case DRAFT -> to == PermissionLifecycleModels.State.IN_REVIEW;
            case IN_REVIEW -> to == PermissionLifecycleModels.State.DRAFT || to == PermissionLifecycleModels.State.APPROVED;
            case APPROVED -> to == PermissionLifecycleModels.State.PUBLISHED;
            case PUBLISHED -> to == PermissionLifecycleModels.State.ACTIVE || to == PermissionLifecycleModels.State.DEPRECATED;
            case ACTIVE -> to == PermissionLifecycleModels.State.SUSPENDED || to == PermissionLifecycleModels.State.DEPRECATED;
            case SUSPENDED -> to == PermissionLifecycleModels.State.DEPRECATED;
            case DEPRECATED -> to == PermissionLifecycleModels.State.RETIRED;
            case RETIRED, ARCHIVED -> false;
        };
        return valid ? new PermissionLifecycleModels.TransitionResult(true, from, to, List.of())
                : invalid(from, to, "Lifecycle transition is not permitted without an approved governance workflow");
    }

    public PermissionLifecycleModels.RuntimeDecision runtimeDecision(String permission, PermissionLifecycleModels.State state) {
        String key = normalizer.normalize(permission);
        if (state == null || state == PermissionLifecycleModels.State.DRAFT || state == PermissionLifecycleModels.State.IN_REVIEW
                || state == PermissionLifecycleModels.State.APPROVED || state == PermissionLifecycleModels.State.SUSPENDED
                || state == PermissionLifecycleModels.State.DEPRECATED || state == PermissionLifecycleModels.State.RETIRED
                || state == PermissionLifecycleModels.State.ARCHIVED) {
            return new PermissionLifecycleModels.RuntimeDecision(PermissionLifecycleModels.Decision.DENY, key, state,
                    List.of("Permission lifecycle state is not active or permission is unknown"));
        }
        return new PermissionLifecycleModels.RuntimeDecision(PermissionLifecycleModels.Decision.BLOCKED, key, state,
                List.of("Runtime authorization remains owned by existing enforcement; lifecycle projection grants nothing"));
    }

    private PermissionLifecycleModels.TransitionResult invalid(PermissionLifecycleModels.State from,
                                                                PermissionLifecycleModels.State to, String reason) {
        return new PermissionLifecycleModels.TransitionResult(false, from, to, List.of(reason));
    }

    private PermissionLifecycleModels.Protection protection(String key) {
        if (key.startsWith("security.") || key.startsWith("identity.") || key.endsWith(".permissions.manage")
                || key.endsWith(".refund.approve") || key.endsWith(".decision.override")) {
            return PermissionLifecycleModels.Protection.PROTECTED;
        }
        if (key.startsWith("billing.") || key.startsWith("verification.")) return PermissionLifecycleModels.Protection.HIGH_RISK;
        return PermissionLifecycleModels.Protection.STANDARD;
    }
}
