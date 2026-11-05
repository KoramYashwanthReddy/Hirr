# HUSP Module 78 — Architecture Overview

## Zero-Result Recovery and Alternative Query Recommendations Subsystem

### 1. Executive Summary & Core Objective

Module 78 of the Hirr Unified Search Platform (HUSP) provides a production-grade, deterministic, and explainable search recovery subsystem. In recruitment platforms, recruiters and hiring managers frequently execute searches that yield zero or low results because of over-constrained criteria:
- Multiple mandatory skill conjunctions (`Java AND Spring Boot AND PostgreSQL AND Docker AND Kubernetes AND AWS`).
- Narrow or inverted numeric experience brackets (`experience: 5-5` or `experience: 8-4`).
- Strict city-level location filters without regional or remote allowance (`San Jose` with no San Francisco Bay Area / remote).
- Unclosed syntax quotes or typographical errors.

Module 78 detects these failure modes, analyzes the root cause of restriction, and generates transparent, deterministic alternative recommendations.

**Fundamental Invariant**: The system **never silently modifies** the user's original query or executes a broadened query without explicit user action and confirmation.

---

### 2. Architectural Blueprint

```mermaid
flowchart TD
    subgraph Client ["Frontend Search Interface (Vanilla JS)"]
        UI[Search Results Feed & Empty State]
        Banner[Zero / Low-Result Recovery Banner]
        Modal[Alternative Query Preview Modal]
        RevertBar[Revert to Original Query Bar]
    end

    subgraph API ["REST API Layer"]
        Ctrl[SearchZeroResultRecoveryController / ServiceController]
    end

    subgraph ServiceLayer ["Recovery Domain Subsystem"]
        Service[SearchZeroResultRecoveryServiceImpl]
        Engine[DeterministicRecoveryAnalysisEngine]
        Auditor[SearchRecoveryAuditRepository]
    end

    subgraph Dictionaries ["Canonical Knowledge Bases (Module 76 / 66)"]
        Skills[CanonicalSkillDictionary]
        Titles[CanonicalJobTitleDictionary]
        Locations[CanonicalLocationDictionary]
        NLP[DeterministicNlpAssistanceEngine]
    end

    UI -->|Low / Zero Results Detected| Ctrl
    Ctrl --> Service
    Service --> Engine
    Engine --> Skills
    Engine --> Titles
    Engine --> Locations
    Engine --> NLP
    Service --> Auditor
    Service -->|RecoveryAnalysisResponse| Ctrl
    Ctrl --> Banner
    Banner -->|Preview Click| Modal
    Banner -->|Apply & Search| UI
    UI --> RevertBar
```

---

### 3. Core Architectural Principles

1. **Deterministic & Explainable**: All recovery suggestions stem from strict rules, canonical taxonomy relationships, and verified geographic hierarchies. No probabilistic non-deterministic LLM hallucination is permitted.
2. **Explicit User Control**: The user retains full agency. A recommendation is only applied when the user clicks "Apply & Search" or confirms via the preview modal.
3. **Reversibility**: When a user applies an alternative search, a persistent floating revert bar enables instant one-click return to the original query.
4. **Mandatory Constraint Preservation**: Mandatory business rules, tenant isolation (`company_id`), and role permissions are never relaxed during recovery.

