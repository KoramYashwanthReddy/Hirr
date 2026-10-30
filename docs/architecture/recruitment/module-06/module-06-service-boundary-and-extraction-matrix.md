# HirrApp — Module 06 Deliverable 3: Service Boundary & Extraction Prioritization Matrix

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 06 — Recruitment Microservices Architecture & Migration Strategy
- **Deliverable:** Deliverable 3 — Service Boundary & Extraction Prioritization Matrix
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Principal Software Architect, Modernization Specialist
- **Status:** APPROVED / CANONICAL EXTRACTION PRIORITIZATION

### Executive Overview
This document scores and prioritizes all candidate services for extraction from the HirrApp monolith. To avoid premature distributed complexity, every candidate is rigorously evaluated across 11 objective architectural dimensions using a standardized 1–5 scoring scale (where 5 represents maximum feasibility and value).

---

## 2. Extraction Scoring Methodology (1–5 Scale)

| Score | Business Value / Benefit | Technical Feasibility / Risk |
| :---: | :--- | :--- |
| **5** | Extreme benefit (Independent scaling, isolated failure domain) | Negligible risk (Zero coupling, pure read/event sink) |
| **4** | High benefit (Substantial operational autonomy) | Low risk (Loose coupling, simple data isolation) |
| **3** | Moderate benefit | Manageable risk (Requires DTO decoupling) |
| **2** | Low benefit (Overkill for current scale) | High risk (Shared ACID transactions, deep joins) |
| **1** | Negative benefit (Increased latency, distributed lock hell) | Extreme risk (Violates data invariants, cyclic deps) |

---

## 3. Comprehensive Service Extraction Prioritization Matrix

| Candidate Service | Business Cohesion | Implementation Maturity | Dependency Decoupling | Data Isolation Feasibility | Independent Scaling Value | Failure Isolation Value | Security Boundary Value | Low Migration Risk | Low Operational Overhead | Verification Readiness | Total Score (Max 50) | Extraction Disposition & Target Phase |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| **Notification Delivery Worker** | 5 | 4 | 5 | 5 | 5 | 5 | 3 | 5 | 4 | 4 | **45 / 50** | **TIER 1: FIRST EXTRACTION CANDIDATE (Phase 4)** |
| **Recruitment Analytics Service** | 5 | 3 | 5 | 4 | 5 | 4 | 3 | 4 | 4 | 4 | **41 / 50** | **TIER 1: SECOND EXTRACTION CANDIDATE (Phase 4)** |
| **Offer & Contract Service** | 5 | 1 | 4 | 4 | 3 | 4 | 5 | 3 | 3 | 3 | **35 / 50** | **TIER 2: TARGET EXTRACTION (Phase 5)** |
| **Pre-Hire Verification Service** | 5 | 1 | 4 | 4 | 3 | 4 | 4 | 3 | 3 | 3 | **34 / 50** | **TIER 2: TARGET EXTRACTION (Phase 5)** |
| **Interview & Calendar Service** | 4 | 4 | 3 | 3 | 3 | 4 | 3 | 2 | 2 | 3 | **31 / 50** | **TIER 3: CONDITIONAL FUTURE EXTRACTION (Phase 6)**|
| **Candidate Career Passport** | 4 | 2 | 4 | 3 | 3 | 3 | 4 | 3 | 3 | 2 | **31 / 50** | **TIER 3: CONDITIONAL FUTURE EXTRACTION (Phase 6)**|
| **Screening & Assessment** | 4 | 4 | 3 | 3 | 2 | 2 | 2 | 2 | 2 | 3 | **27 / 50** | **RETAIN IN MODULAR MONOLITH CORE** |
| **Hiring Decision Engine** | 4 | 3 | 2 | 2 | 1 | 2 | 4 | 2 | 2 | 2 | **24 / 50** | **RETAIN IN MODULAR MONOLITH CORE** |
| **Application Lifecycle Core** | 5 | 5 | 1 | 1 | 2 | 1 | 3 | 1 | 1 | 3 | **23 / 50** | **PERMANENT MONOLITH ANCHOR (Zero Extraction)** |
| **Pipeline & Kanban Service** | 3 | 4 | 1 | 1 | 2 | 1 | 2 | 1 | 1 | 3 | **19 / 50** | **COMBINE WITH APPLICATION CORE** |
| **Job Management Service** | 4 | 5 | 1 | 1 | 2 | 1 | 2 | 1 | 1 | 3 | **21 / 50** | **RETAIN IN MODULAR MONOLITH CORE** |
| **Identity & Access Management** | 5 | 5 | 2 | 2 | 2 | 1 | 4 | 1 | 1 | 3 | **26 / 50** | **RETAIN IN MODULAR MONOLITH CORE** |

---

## 4. Priority Tiers & Extraction Strategy

### Tier 1: Asynchronous Edge Services (Phase 4)
- **Notification Delivery Worker (Score: 45/50):** Asynchronous outbox consumer. Extraction isolates third-party SMTP and push notification latency spikes with zero transactional risk to the core database.
- **Recruitment Analytics Service (Score: 41/50):** Read-only projection consumer. Offloads heavy pipeline funnel aggregations to a read replica or analytical database, protecting core transactional throughput.

### Tier 2: Self-Contained Governance Domains (Phase 5)
- **Offer & Contract Service (Score: 35/50):** Strict boundary, high compliance and privacy requirements. Implemented as an in-process module first in Phase 3, then extracted cleanly once stable.
- **Pre-Hire Verification Service (Score: 34/50):** Asynchronous third-party integration boundary gating final hire confirmation.

### Retained Core: Permanent Modular Monolith Anchor
- **Application Lifecycle, Pipelines, Jobs, and Identity:** Retained together inside the monolithic core. High-frequency relational joins and strict ACID consistency requirements make physical separation counterproductive.

