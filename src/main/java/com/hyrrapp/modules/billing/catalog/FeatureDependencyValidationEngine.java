package com.hyrrapp.modules.billing.catalog;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.catalog.dto.DependencyValidationResult;
import com.hyrrapp.modules.billing.catalog.dto.FeatureCatalogDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class FeatureDependencyValidationEngine {

    private final ObjectMapper objectMapper;

    /**
     * Validates the integrity of the full feature catalog graph.
     * Detects missing references, self-dependencies, contradictions, and cycles.
     */
    public DependencyValidationResult validateFeatureGraph(Collection<FeatureCatalogEntryEntity> features) {
        DependencyValidationResult result = new DependencyValidationResult();
        if (features == null || features.isEmpty()) {
            return result;
        }

        Map<String, FeatureCatalogEntryEntity> featureMap = new HashMap<>();
        Map<String, List<String>> dependencyGraph = new HashMap<>();
        Map<String, List<String>> incompatibilityGraph = new HashMap<>();

        for (FeatureCatalogEntryEntity feat : features) {
            String key = feat.getFeatureKey();
            featureMap.put(key, feat);

            List<String> deps = parseJsonList(feat.getDependenciesJson());
            dependencyGraph.put(key, deps);

            List<String> incompats = parseJsonList(feat.getIncompatibilitiesJson());
            incompatibilityGraph.put(key, incompats);
        }

        // 1. Verify existence, self-dependency, and contradictions
        for (FeatureCatalogEntryEntity feat : features) {
            String key = feat.getFeatureKey();
            List<String> deps = dependencyGraph.getOrDefault(key, Collections.emptyList());
            List<String> incompats = incompatibilityGraph.getOrDefault(key, Collections.emptyList());

            for (String dep : deps) {
                if (dep.equalsIgnoreCase(key)) {
                    result.addError("Feature '" + key + "' cannot depend on itself.");
                } else if (!featureMap.containsKey(dep)) {
                    result.addError("Feature '" + key + "' references non-existent dependency '" + dep + "'.");
                    result.getMissingDependencies().add(dep);
                }
            }

            for (String inc : incompats) {
                if (inc.equalsIgnoreCase(key)) {
                    result.addError("Feature '" + key + "' cannot be marked incompatible with itself.");
                } else if (!featureMap.containsKey(inc)) {
                    result.addWarning("Feature '" + key + "' references non-existent incompatible feature '" + inc + "'.");
                }

                if (deps.contains(inc)) {
                    result.addError("Feature '" + key + "' has contradictory rules: '" + inc + "' is both required and incompatible.");
                }
            }
        }

        // 2. Cycle detection across the entire graph
        List<String> cycles = detectCycles(dependencyGraph);
        if (!cycles.isEmpty()) {
            for (String cycle : cycles) {
                result.addError("Circular dependency detected in catalog: " + cycle);
                result.getCircularDependencyChains().add(cycle);
            }
        }

        return result;
    }

    /**
     * Validates a plan's selected features against dependency and incompatibility rules.
     */
    public DependencyValidationResult validatePlanFeatureSelection(
            Map<String, Boolean> featureEnabledMap,
            Map<String, String> featureConfigs,
            Map<String, FeatureCatalogDto> catalogMap
    ) {
        DependencyValidationResult result = new DependencyValidationResult();
        if (featureEnabledMap == null || catalogMap == null) {
            return result;
        }

        Set<String> enabledFeatures = new HashSet<>();
        for (Map.Entry<String, Boolean> entry : featureEnabledMap.entrySet()) {
            if (Boolean.TRUE.equals(entry.getValue())) {
                enabledFeatures.add(entry.getKey());
            }
        }

        Map<String, List<String>> activeGraph = new HashMap<>();

        for (String featKey : enabledFeatures) {
            FeatureCatalogDto feat = catalogMap.get(featKey);
            if (feat == null) {
                result.addError("Selected feature '" + featKey + "' is not registered in the feature catalog.");
                continue;
            }

            List<String> deps = feat.getDependencies() != null ? feat.getDependencies() : parseJsonList(feat.getDependenciesJson());
            activeGraph.put(featKey, deps);

            // Check required dependencies
            for (String req : deps) {
                if (!enabledFeatures.contains(req)) {
                    FeatureCatalogDto reqFeat = catalogMap.get(req);
                    String reqName = reqFeat != null ? reqFeat.getDisplayName() : req;
                    result.addError("Feature '" + feat.getDisplayName() + "' requires dependency '" + reqName + "' (" + req + ") to be enabled.");
                    result.getMissingDependencies().add(req);
                }
            }

            // Check incompatibilities
            List<String> incompats = feat.getIncompatibilities() != null ? feat.getIncompatibilities() : parseJsonList(feat.getIncompatibilitiesJson());
            for (String inc : incompats) {
                if (enabledFeatures.contains(inc)) {
                    FeatureCatalogDto incFeat = catalogMap.get(inc);
                    String incName = incFeat != null ? incFeat.getDisplayName() : inc;
                    result.addError("Feature '" + feat.getDisplayName() + "' is incompatible with enabled feature '" + incName + "' (" + inc + ").");
                    result.getIncompatibleFeatures().add(inc);
                }
            }
        }

        // Cycle detection on selected subgraph
        List<String> cycles = detectCycles(activeGraph);
        if (!cycles.isEmpty()) {
            for (String cycle : cycles) {
                result.addError("Circular dependency detected in plan selection: " + cycle);
                result.getCircularDependencyChains().add(cycle);
            }
        }

        return result;
    }

    /**
     * Resolves all transitive dependencies that must be enabled when a feature is selected.
     */
    public Set<String> resolveCascadingDependencies(String featureKey, Map<String, FeatureCatalogDto> catalog) {
        Set<String> resolved = new LinkedHashSet<>();
        Queue<String> queue = new LinkedList<>();
        queue.add(featureKey);

        Set<String> visited = new HashSet<>();
        while (!queue.isEmpty()) {
            String current = queue.poll();
            if (!visited.add(current)) {
                continue;
            }

            FeatureCatalogDto feat = catalog.get(current);
            if (feat != null) {
                List<String> deps = feat.getDependencies() != null ? feat.getDependencies() : parseJsonList(feat.getDependenciesJson());
                for (String dep : deps) {
                    if (!dep.equalsIgnoreCase(featureKey) && !resolved.contains(dep)) {
                        resolved.add(dep);
                        queue.add(dep);
                    }
                }
            }
        }
        return resolved;
    }

    /**
     * Resolves which currently enabled features depend on the specified feature.
     */
    public Set<String> resolveDependents(String featureKey, Collection<String> currentlySelected, Map<String, FeatureCatalogDto> catalog) {
        Set<String> dependents = new LinkedHashSet<>();
        if (currentlySelected == null) {
            return dependents;
        }

        for (String selected : currentlySelected) {
            if (selected.equalsIgnoreCase(featureKey)) {
                continue;
            }
            Set<String> cascaded = resolveCascadingDependencies(selected, catalog);
            if (cascaded.contains(featureKey)) {
                dependents.add(selected);
            }
        }
        return dependents;
    }

    private List<String> detectCycles(Map<String, List<String>> graph) {
        List<String> cycles = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Set<String> recStack = new HashSet<>();

        for (String node : graph.keySet()) {
            findCyclesDfs(node, graph, visited, recStack, new ArrayList<>(), cycles);
        }
        return cycles;
    }

    private void findCyclesDfs(
            String current,
            Map<String, List<String>> graph,
            Set<String> visited,
            Set<String> recStack,
            List<String> path,
            List<String> cycles
    ) {
        if (recStack.contains(current)) {
            int cycleStart = path.indexOf(current);
            if (cycleStart >= 0) {
                List<String> cyclePath = new ArrayList<>(path.subList(cycleStart, path.size()));
                cyclePath.add(current);
                cycles.add(String.join(" -> ", cyclePath));
            }
            return;
        }

        if (visited.contains(current)) {
            return;
        }

        visited.add(current);
        recStack.add(current);
        path.add(current);

        List<String> neighbors = graph.getOrDefault(current, Collections.emptyList());
        for (String neighbor : neighbors) {
            findCyclesDfs(neighbor, graph, visited, recStack, path, cycles);
        }

        recStack.remove(current);
        path.remove(path.size() - 1);
    }

    private List<String> parseJsonList(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json.trim(), new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.debug("Unable to parse JSON list: {}", json);
            return Collections.emptyList();
        }
    }
}

