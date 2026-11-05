# HirrApp Module 27 — Feature Catalog and Entitlement Service Architecture

## 1. Executive Summary

Module 27 establishes the central source of truth for **Feature Definitions**, **Entitlement Governance**, and **Dynamic Checkbox-Based Plan Construction** across HirrApp's recruitment management platform. In strict accordance with the fixed 50-module microservices roadmap:

* **Module 26 (Preceding Dependency)** owns the subscription lifecycle, billing provider integration, and subscription state (`ACTIVE`, `PAST_DUE`, `CANCELED`).
* **Module 27 (Current Implementation)** defines canonical platform features, deterministic dependency and incompatibility graphs, versioned plan definitions, dynamic administrative configuration, and the authoritative entitlement evaluation engine.
* **Module 28 (Upcoming Dependency)** consumes the evaluated entitlement contracts and published plan configurations to enforce runtime quotas, concurrency-safe distributed counters, and API gateway rate-limiting.

Crucially, Module 27 restricts entitlements strictly to **recruitment workflow operations** (pipelines, candidate screening, interview scheduling, scorecards, hiring decisions, offers, messaging, and recruitment analytics). It excludes job-posting promotional quotas and contains zero artificial intelligence (AI) mechanisms, preserving strict adherence to platform architectural boundaries.

---

## 2. High-Level Architecture Diagram

```mermaid
flowchart TD
    subgraph SuperAdmin["Super Admin Console (Vanilla JS / HTML5)"]
        UI["Plan Builder UI (/app/superadmin/plan-builder)"]
        DEP_VIEW["Dependency Visualizer & Cascading Toggle"]
        DIFF_MODAL["Review & Diff Confirmation Modal"]
    end

    subgraph Module27["Module 27: Feature Catalog & Entitlement Service"]
        CATALOG_SVC["SubscriptionFeatureCatalogService"]
        DEP_ENGINE["FeatureDependencyValidationEngine (DFS Cycle Detection)"]
        PLAN_BUILDER["DynamicPlanBuilderService"]
        EVAL_SVC["RecruitmentEntitlementEvaluationService"]
        PUB_SVC["ControlledPlanPublishingService"]
        
        CACHE[("Redis Entitlement Cache (5-min TTL)")]
        DB[("PostgreSQL 5432: billing_feature_catalog, billing_plan_capabilities, billing_plan_versions")]
    end

    subgraph Module26["Module 26: Subscription Service"]
        SUB_SVC["SubscriptionRepository / Service"]
        BILLING["Payment Gateway & Invoicing"]
    end

    subgraph Module28["Module 28: Entitlement Enforcement (Future)"]
        GATEWAY["API Gateway & Service Filters"]
        RATE_LIMITER["Distributed Redis Quota Counters"]
    end

    UI -->|"Validate Dependencies / Review Config"| PLAN_BUILDER
    PLAN_BUILDER --> DEP_ENGINE
    PLAN_BUILDER --> CATALOG_SVC
    PUB_SVC -->|"Publish Draft (Immutable Version)"| DB
    
    GATEWAY -->|"GET /api/v1/entitlements/evaluate"| EVAL_SVC
    EVAL_SVC -->|"Read Sub State"| SUB_SVC
    EVAL_SVC -->|"Check Cache"| CACHE
    EVAL_SVC -->|"Fallback DB Query"| DB
    EVAL_SVC -->|"Evaluate Dependency Rules"| DEP_ENGINE
    EVAL_SVC -->|"Publish Entitlement Evaluation Contract"| GATEWAY
    RATE_LIMITER -.->|"Enforce Limits (Module 28)"| GATEWAY
```

---

## 3. Core Architectural Principles

1. **Separation of Concerns:** Feature capabilities, plan definitions, and entitlement evaluation belong to Module 27; subscription lifecycle belongs to Module 26; real-time counter decrementing and request blocking belongs to Module 28.
2. **Deterministic Dependency Resolution:** Dependencies are modeled as a directed acyclic graph (DAG). The validation engine executes topological verification and Depth-First Search (DFS) cycle detection, preventing circular references, broken prerequisites, and mutually incompatible selections.
3. **Plan Version Immutability:** Once a subscription plan version is transitioned to `PUBLISHED`, its feature capabilities and limits are sealed. Ongoing administrative edits create new `DRAFT` versions, protecting existing tenant billing grandfathering and auditable contracts.
4. **Resilient High-Throughput Entitlement Evaluation:** Machine-readable evaluation contracts are evaluated with tenant-isolated Redis caching (5-minute TTL), with automatic invalidation upon subscription lifecycle transitions or plan updates. Inactive or missing subscriptions fail open to deterministic `FREE` tier defaults.
5. **Strict Recruitment Boundary:** Only candidate application pipelines, screening, interview scheduling, scorecards, hiring workflows, offer management, messaging, and pipeline analytics are entitled. No AI capabilities exist.

