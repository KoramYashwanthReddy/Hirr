package com.hyrrapp.common.contract.permissionconstraint;

import com.hyrrapp.common.contract.permission.PermissionIdentifierNormalizer;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PermissionConstraintService {
    private final PermissionRegistryService registry;
    private final PermissionIdentifierNormalizer normalizer;

    public PermissionConstraintModels.Policy policy() {
        return new PermissionConstraintModels.Policy("1.0", false, false, false,
                List.of("default deny", "explicit deny takes precedence", "cycles fail closed",
                        "missing prerequisites never become implicit grants", "unknown constraints are rejected"),
                List.of("Module 18 is NO-GO", "no persisted dependency/conflict authority",
                        "no approved explicit deny registry", "runtime authorization is not rewired"));
    }

    public PermissionConstraintModels.ConstraintInventory inventory() {
        return new PermissionConstraintModels.ConstraintInventory(Map.of(), Map.of(), List.of());
    }

    public PermissionConstraintModels.Readiness readiness() {
        return new PermissionConstraintModels.Readiness("NO_GO", 0, 0, 0,
                List.of("constraint analysis is fail-closed", "no active deny can be bypassed by this layer",
                        "no mutation surface is exposed"), policy().blockers());
    }

    public PermissionConstraintModels.ConstraintAnalysis analyze(String permission,
                                                                  Collection<String> granted,
                                                                  Collection<String> explicitDenied) {
        String key = normalizer.normalize(permission);
        Set<String> grantedKeys = normalize(granted);
        Set<String> deniedKeys = normalize(explicitDenied);
        List<String> warnings = new ArrayList<>();
        if (key.isBlank() || registry.definitions().stream().noneMatch(item -> item.key().equals(key))) {
            return new PermissionConstraintModels.ConstraintAnalysis(PermissionConstraintModels.Decision.DENY,
                    key, List.of(), List.of(), deniedKeys.contains(key) ? List.of(key) : List.of(),
                    List.of("Unknown permission definitions fail closed"));
        }
        if (deniedKeys.contains(key)) {
            return new PermissionConstraintModels.ConstraintAnalysis(PermissionConstraintModels.Decision.DENY,
                    key, List.of(), List.of(), List.of(key), List.of("Explicit deny has precedence"));
        }
        if (!grantedKeys.contains(key)) warnings.add("Permission is not present in the supplied grant set");
        return new PermissionConstraintModels.ConstraintAnalysis(
                grantedKeys.contains(key) ? PermissionConstraintModels.Decision.BLOCKED : PermissionConstraintModels.Decision.DENY,
                key, List.of(), List.of(), List.of(), List.copyOf(warnings));
    }

    public PermissionConstraintModels.GraphValidation validateGraph(Map<String, ? extends Collection<String>> graph) {
        Map<String, Set<String>> normalized = new LinkedHashMap<>();
        graph.forEach((node, edges) -> normalized.put(normalizer.normalize(node), normalize(edges)));
        List<String> cycles = new ArrayList<>();
        for (String node : normalized.keySet()) detect(node, normalized, new HashSet<>(), new ArrayList<>(), cycles);
        return new PermissionConstraintModels.GraphValidation(cycles.isEmpty(), List.copyOf(new HashSet<>(cycles)),
                cycles.isEmpty() ? List.of() : List.of("Circular permission dependencies are rejected"));
    }

    private void detect(String node, Map<String, Set<String>> graph, Set<String> visiting,
                        List<String> path, List<String> cycles) {
        if (!visiting.add(node)) {
            int start = path.indexOf(node);
            cycles.add(String.join(" -> ", start < 0 ? path : path.subList(start, path.size())) + " -> " + node);
            return;
        }
        path.add(node);
        for (String next : graph.getOrDefault(node, Set.of())) if (graph.containsKey(next)) detect(next, graph, visiting, path, cycles);
        path.remove(path.size() - 1);
        visiting.remove(node);
    }

    private Set<String> normalize(Collection<String> values) {
        if (values == null) return Set.of();
        Set<String> result = new HashSet<>();
        for (String value : values) if (value != null && !value.isBlank()) result.add(normalizer.normalize(value));
        return result;
    }
}
