# Module 32: Integration Boundaries with Module 31 & Module 33

## 1. Context & Roadmap Boundaries

Module 32 sits between the recommendation execution capabilities delivered in Module 31 and the event-driven workflow automation platform assigned to Module 33.

```mermaid
flowchart LR
    M30["Module 30<br/>Subscription Policies<br/>& Company Overrides"] -->|Entitlement Check| M31
    M31["Module 31<br/>Recommendation Engine<br/>(Deterministic Scoring & NBA)"] -->|Produces Scores & Explanations| M32
    M32["Module 32<br/>Recommendation Governance<br/>(Evaluation, Findings, Fairness)"] -->|Emits Governance Finding Events| M33
    M33["Module 33<br/>Automation & Workflows<br/>(Rule Builder, Dry Runs, Actions)"]
```

---

## 2. Integration with Module 31 (Recommendation Engine)

### 2.1 Reused Contracts
- **`DeterministicRelevanceScoringEngine`**: Module 32 delegates explanation inspection directly to `evaluateCandidateForJob(candidateId, jobId)` to verify traceability against canonical database entities.
- **`DeterministicRelevanceScoreDto`**: Supplies the 5 weighted sub-scores, skill match/missing arrays, policy version string (`v1.0-deterministic`), and explanation lines.
- **`FeedbackType`**: Extended with governance categories (`HELPFUL`, `NOT_HELPFUL`, `INCORRECT_DATA`, `OUTCOME_ACTIONED`) while preserving full backward compatibility with Module 31's suppression logic.

### 2.2 Preserved Integrity
Module 32 **never** recalculates scores using alternative algorithms, nor does it override Module 31's deterministic weights. All quality evaluations treat Module 31's output as the authoritative source of recommendation behavior.

---

## 3. Hand-off Boundary to Module 33 (Automation & Workflows)

### 3.1 Strict Non-Preemption of Module 33
Module 32 is strictly limited to:
- Detecting anomalies and creating reviewable findings (`RecommendationGovernanceFindingEntity`).
- Evaluating operational disparity without autonomous interventions.
- Maintaining an auditable review lifecycle for human administrators.

Module 32 **does not**:
- Implement an automated rule builder or generic workflow engine.
- Execute dry runs of administrative automations.
- Autonomously alter production recommendation weights or database triggers.

### 3.2 Event Integration for Module 33
Module 32 produces finding events that can later serve as triggers for Module 33's workflow engine:
- `RecommendationGovernanceFindingCreated`: Can trigger an automated email alert or Slack notification in Module 33.
- `RecommendationEvaluationCompleted`: Can trigger automated weekly digest generation in Module 33.
- `OperationalDisparityDetected`: Can trigger an automated requisition audit workflow in Module 33.

