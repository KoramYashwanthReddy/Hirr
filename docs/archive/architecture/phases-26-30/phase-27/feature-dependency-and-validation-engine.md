# HirrApp Module 27 — Feature Dependency & Validation Engine

## 1. Engine Architecture

The `FeatureDependencyValidationEngine` (`com.hyrrapp.modules.billing.catalog.FeatureDependencyValidationEngine`) is a high-performance, deterministic graph evaluation component responsible for ensuring data integrity across feature registration, plan configuration, and live runtime entitlement resolution.

```mermaid
graph TD
    subgraph Inputs["Engine Evaluation Inputs"]
        GRAPH["Full Feature Catalog Graph"]
        PLAN_SELECTION["Plan Feature Selection (Draft Config)"]
        RUNTIME_ENTITLEMENT["Runtime Evaluated Entitlement Map"]
    end

    subgraph ValidationPipelines["Validation Engine Sub-Routines"]
        CYCLE_DETECTOR["DFS Cycle Detection (Detects A -> B -> C -> A)"]
        PREREQ_VERIFIER["Prerequisite Dependency Checker"]
        INCOMPAT_VERIFIER["Mutual Exclusivity / Incompatibility Checker"]
        CONTRADICTION_CHECKER["Contradiction Detector (Required & Incompatible)"]
        CASCADING_RESOLVER["Upstream Requirement Resolver"]
        DOWNSTREAM_RESOLVER["Downstream Impact Resolver"]
    end

    subgraph Outputs["Validation Results"]
        RESULT["DependencyValidationResult (valid, errors, warnings, missing, cycles)"]
    end

    GRAPH --> CYCLE_DETECTOR
    GRAPH --> CONTRADICTION_CHECKER
    PLAN_SELECTION --> PREREQ_VERIFIER
    PLAN_SELECTION --> INCOMPAT_VERIFIER
    RUNTIME_ENTITLEMENT --> PREREQ_VERIFIER
    
    CYCLE_DETECTOR --> RESULT
    PREREQ_VERIFIER --> RESULT
    INCOMPAT_VERIFIER --> RESULT
    CONTRADICTION_CHECKER --> RESULT
```

---

## 2. Mathematical Formalization & Graph Theory

Let the feature catalog be represented as a directed graph $G = (V, E_D, E_I)$ where:
* $V$ is the set of all canonical features $v \in V$.
* $E_D \subseteq V \times V$ is the directed set of dependency edges, where $(u, v) \in E_D$ denotes that feature $u$ strictly requires feature $v$.
* $E_I \subseteq V \times V$ is the undirected symmetric relation of mutual incompatibility, where $(u, v) \in E_I \iff (v, u) \in E_I$ denotes that features $u$ and $v$ cannot both be enabled simultaneously in the same plan.

### Invariant 1: Acyclicity (No Circular Dependencies)
The subgraph $(V, E_D)$ must be a Directed Acyclic Graph (DAG):
$$\forall v \in V, \quad v \notin \text{Reach}(v, E_D)$$

The engine verifies this using an iterative DFS with recursion stack tracking:
```java
private void findCyclesDfs(String current, Map<String, List<String>> graph, 
                           Set<String> visited, Set<String> recStack, 
                           List<String> path, List<String> cycles) {
    if (recStack.contains(current)) {
        int cycleStart = path.indexOf(current);
        if (cycleStart >= 0) {
            List<String> cyclePath = new ArrayList<>(path.subList(cycleStart, path.size()));
            cyclePath.add(current);
            cycles.add(String.join(" -> ", cyclePath));
        }
        return;
    }
    if (visited.contains(current)) return;
    visited.add(current);
    recStack.add(current);
    path.add(current);
    for (String neighbor : graph.getOrDefault(current, Collections.emptyList())) {
        findCyclesDfs(neighbor, graph, visited, recStack, path, cycles);
    }
    recStack.remove(current);
    path.remove(path.size() - 1);
}
```

### Invariant 2: Non-Contradiction
A feature cannot simultaneously require and be incompatible with another feature:
$$\forall u, v \in V, \quad (u, v) \in E_D \implies (u, v) \notin E_I$$

### Invariant 3: Plan Completeness
For any active plan $P \subseteq V$:
$$\forall u \in P, \quad (u, v) \in E_D \implies v \in P$$

### Invariant 4: Plan Compatibility
For any active plan $P \subseteq V$:
$$\forall u, v \in P, \quad (u, v) \notin E_I$$

---

## 3. Cascading & Dependent Resolution Algorithms

1. **`resolveCascadingDependencies(featureKey, catalog)`**: Recursively traverses upstream dependencies using BFS/DFS with a visited set, returning the transitive closure of all prerequisite features required to activate `featureKey`.
2. **`resolveDependents(featureKey, currentlySelected, catalog)`**: Tests all currently active features $f \in \text{currentlySelected}$ against `resolveCascadingDependencies(f, catalog)`. If `featureKey` is in the dependency closure of $f$, then $f$ is marked as a dependent that will be broken if `featureKey` is deselected.

