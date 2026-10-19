# Module 2 — Stage Prerequisite Rules & Dependency Graph Validation

## 1. Overview
The verification engine models workflow stages as a Directed Acyclic Graph (DAG), where nodes represent verification stages and directed edges represent explicit prerequisite dependencies.

Before a workflow configuration can be saved or published, it undergoes rigorous topological validation to ensure determinism and deadlock freedom.

## 2. Topological Graph Validation Rules
Implemented in [VerificationWorkflowConfigServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/impl/VerificationWorkflowConfigServiceImpl.java#L130-L210):

1. **Uniqueness Rule**:
   - Every stage within a workflow version must have a unique `stageKey`. Duplicate keys cause validation failure.

2. **Self-Reference Prohibition**:
   - A stage cannot depend on itself: `stage.prerequisites.contains(stage.key) == false`.

3. **Referential Integrity**:
   - Every key listed in `prerequisiteStageKeys` must reference a valid stage defined within the same workflow version. Dangling references are rejected with an explicit error.

4. **Cycle Detection (Acyclicity)**:
   - Evaluated using Depth-First Search (DFS) with 3-color node tracking (WHITE = Unvisited, GRAY = Active in current recursion stack, BLACK = Visited and verified acyclic).
   - Any back-edge (encountering a GRAY node) identifies a cycle (e.g., A -> B -> C -> A) and immediately fails validation.

5. **Forward Ordering Validation**:
   - A stage cannot require a prerequisite whose `displayOrder` is greater than or equal to its own. This guarantees that user progress moves forward predictably.

6. **Terminal Activation Reachability**:
   - The final stage must be of type `DECISION_ACTIVATION`, guaranteeing that all prerequisite stages can be completed before final platform activation.

## 3. Runtime Prerequisite Evaluation
During stage execution:
1. When a Company Owner requests to start a stage via `POST /api/company-verification/workflow/stages/{stageKey}/start`:
   - The engine retrieves all prerequisites declared for `stageKey`.
   - For each prerequisite stage:
     - If the stage is marked `isApplicable == false` (or `status == NOT_APPLICABLE`), the prerequisite is considered satisfied.
     - Otherwise, the prerequisite must have `status == COMPLETED`.
   - If any applicable prerequisite is not `COMPLETED`, the call throws `IllegalStateException("Cannot start stage ... until all prerequisite stages are COMPLETED")`.

2. The response includes a list of unmet prerequisite stage names so the frontend can display exact user-friendly guidance.
