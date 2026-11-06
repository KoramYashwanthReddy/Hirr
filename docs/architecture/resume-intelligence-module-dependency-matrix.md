# HirrApp Enterprise Resume Intelligence & Profile Enrichment
## 25-Module Dependency Matrix & Implementation Roadmap — Module 01

**Document ID:** MATRIX-MODULES-001  
**Status:** AUTHORITATIVE BASELINE  
**Date:** 2026-11-05  

---

### Phase 1 — Document Processing Foundation

| Module # | Module Name | Direct Dependencies | Implementation Status | Readiness Status | Blocking Prerequisites | Owning Capabilities |
|:---:|:---|:---:|:---:|:---:|:---|:---|
| **01** | Resume Intelligence Architecture & Existing-System Integration | None | `COMPLETED` | `READY` | None | Architecture Audit, Readiness API, Admin Dashboard, Integration Contracts |
| **02** | Secure Resume Document Ingestion & Validation | 01 | `NOT_STARTED` | `READY` | Module 01 Completion | Hardened Multipart Ingestion, Magic-Byte Guards, Eligibility Checks |
| **03** | Document Text Extraction & Normalization Engine | 01, 02 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Apache Tika / PDFBox in `pom.xml`, Module 02 Ingestion Boundaries | DocumentTextExtractor, Normalization Engine, XXE Disabling |
| **04** | Resume Parsing Domain Model, Persistence & Versioning | 01, 02, 03 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 03 Extraction Output, Database Migration `V147_1` | Parsing Status Schema, Staging Entities, Versioning Lineage |
| **05** | Resume Format Compatibility & Layout Adaptation Engine | 03, 04 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 03 Text Normalization, Module 04 Persistence Model | Multi-Column De-weaving, Layout Adaptation, Table Parsers |

---

### Phase 2 — Deterministic Resume Intelligence

| Module # | Module Name | Direct Dependencies | Implementation Status | Readiness Status | Blocking Prerequisites | Owning Capabilities |
|:---:|:---|:---:|:---:|:---:|:---|:---|
| **06** | Finite-State-Machine Resume Section Recognition | 03, 04, 05 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 05 Layout Normalization | Deterministic Section FSM, Boundary Regex Patterns |
| **07** | Candidate Contact & Personal Information Extraction | 06 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 06 Section Recognition | RFC 5322 Email Parser, E.164 Phone Normalizer, Social Links |
| **08** | Employment History & Career Record Extraction | 06 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 06 Section Recognition | Company Name Tokenizer, Job Title Normalizer, Achievements |
| **09** | Education, Certification, Project & Language Extraction | 06 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 06 Section Recognition | Degree Normalizer, Institution Dictionary, Certifications |
| **10** | Enterprise Skill Taxonomy, Canonicalization & Matching | 06 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 06 Section Recognition, Word-Boundary Aho-Corasick Automaton | Aho-Corasick Skill Matcher, Canonical Taxonomy Synonyms |
| **11** | Employment Timeline, Duration & Experience Intelligence | 08 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 08 Career History | DateIntervalMerger, Overlap Coalescing, Seniority Scorer |
| **12** | Resume Quality Assessment & Completeness Validation | 07, 08, 09, 10, 11 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Phase 2 Extraction Modules | Completeness Scorer, Section Balance Validator, Readability Score |

---

### Phase 3 — Processing, Review & Profile Enrichment

| Module # | Module Name | Direct Dependencies | Implementation Status | Readiness Status | Blocking Prerequisites | Owning Capabilities |
|:---:|:---|:---:|:---:|:---:|:---|:---|
| **13** | Extraction Evidence, Confidence & Data Provenance | 12 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 12 Completeness Validation | Character Offset Indexing, Snippet Generator, Confidence Evidence |
| **14** | Asynchronous Processing, Event Orchestration & Failure Recovery | 04, 13 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 04 Persistence, Outbox Consumer Registration | ResumeParsingEventListener, Leased Retry Worker, Dead-Letter Queue |
| **15** | Extraction Staging, Candidate Review & Approval Workflow | 14 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 14 Orchestration, Staging Table Migration | Staging Review Service, Approval Workflow State Machine |
| **16** | Candidate Profile Auto-Enrichment, Conflict Resolution & Audit History | 15 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 15 Approval Flow | Profile Enrichment Service, Conflict Resolver, Provenance Audit |
| **17** | Subscription Entitlements, Parsing Quotas & Usage Accounting | 14, 16 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 14 Orchestration, Commercial Plan Tier Alignment | canParseResume Quota Check, Usage Metering, Tier Enforcement |
| **18** | Existing Job Matching Engine Integration & Explainable Match Scoring | 16 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 16 Profile Auto-Enrichment | CandidateJobMatchingServiceImpl Recalculation Trigger |

---

### Phase 4 — Application Integration & Intelligence

| Module # | Module Name | Direct Dependencies | Implementation Status | Readiness Status | Blocking Prerequisites | Owning Capabilities |
|:---:|:---|:---:|:---:|:---:|:---|:---|
| **19** | Candidate Resume Intelligence UI & Profile Review Experience | 15, 16 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 15 Approval Workflow, Module 16 Enrichment | Candidate Review Wizard, Diff Cards, Batch Approval UI |
| **20** | Recruiter Candidate Search, Skill Filtering & Matching Integration | 18 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 18 Matching Integration | Skill Facet Indexer, Recruiter Talent Search Filter Enhancements |
| **21** | Resume Version Comparison & Change Intelligence | 04, 16 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 04 Versioning, Module 16 Enrichment | Version Diff Engine, Career Progression Tracking |
| **22** | Resume-to-Job Requirement Alignment & Skills Gap Analysis | 18, 20 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 18 Matching, Module 20 Recruiter Search | Requirement Alignment Breakdown, Hard Skill Deficit Analysis |
| **23** | Resume Duplicate Detection & Candidate Record Reconciliation | 07, 08 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 07 Contact, Module 08 Employment Records | Contact Hash Indexer, Duplicate Candidate Reconciler |

---

### Phase 5 — Governance, Operations & Production Readiness

| Module # | Module Name | Direct Dependencies | Implementation Status | Readiness Status | Blocking Prerequisites | Owning Capabilities |
|:---:|:---|:---:|:---:|:---:|:---|:---|
| **24** | Administrative Operations, Monitoring & Observability | 14, 17 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | Module 14 Orchestration, Module 17 Metering | Parsing Throughput Metrics, Error Categorization Dashboard |
| **25** | Security, Privacy, Performance, Reliability & End-to-End Production Verification | 24 | `NOT_STARTED` | `BLOCKED_BY_DEPENDENCY` | All Prior Modules (01–24) | Security Penetration Testing, Latency Benchmarks, Production Sign-off |

