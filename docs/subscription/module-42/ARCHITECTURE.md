# HirrApp Module 42: Payment Fraud Signals & Risk Evaluation Engine Architecture

## 1. Executive Summary

The **Payment Fraud Signals & Risk Evaluation Engine** provides explainable, deterministic, multi-tenant, and policy-driven fraud risk assessment for HirrApp's subscription and payment ecosystem.

### Critical Architectural Principle
> **Fraud risk evaluation complements—not replaces—payment verification, authentication, authorization, ownership validation, or financial reconciliation.**
> * Never mark an unverified payment as successful because risk evaluation returned `ALLOW`.
> * Never reject a cryptographically verified payment solely because a background risk assessment failed unless an explicit business policy governs.
> * A low risk score does not prove a payment is legitimate; a high risk score does not prove fraud.

---

## 2. Core Architectural Components

```mermaid
graph TD
    User([Client / Checkout Flow]) -->|Initiate Payment / Checkout| Orch[Checkout & Payment Orchestrators]
    Orch -->|Collect & Evaluate Signals| RiskEngine[RiskEvaluationService]
    RiskEngine -->|Signal Discovery| Collector[RiskSignalCollector]
    Collector -->|Velocity / History| Repos[(Transactions & Refunds)]
    RiskEngine -->|Active Policy| PolicyService[RiskPolicyService]
    RiskEngine -->|Bounded 0-100 Score| AssessmentDB[(billing_risk_assessments & signals)]
    RiskEngine -->|If Elevated Risk| CaseService[RiskCaseService]
    CaseService -->|Durable Case & Events| CaseDB[(billing_risk_cases & events)]
    Admin([Super Admin Risk Ops Console]) -->|Investigate / Assign / Resolve| CaseService
```

1. **RiskEvaluationService & Impl**: Core orchestrator coordinating signal collection, policy resolution, score calculation, category mapping, decision enforcement, and persistence.
2. **RiskSignalCollector**: Server-side evidence gatherer querying authoritative transaction histories, decline frequencies, refund totals, checkout sessions, and idempotency records.
3. **RiskPolicyService & Impl**: Manages versioned risk policies (`billing_risk_policies`), threshold validation, and controlled lifecycle (`DRAFT` -> `PUBLISHED` -> `RETIRED`).
4. **RiskCaseService & Impl**: Human review queue workflow engine supporting reviewer assignment, case notes, escalation to `CRITICAL`, and structured resolution.
5. **SuperAdminRiskController**: REST API exposing metrics, assessment history, case review queues, and policy administration for Super Admins.
