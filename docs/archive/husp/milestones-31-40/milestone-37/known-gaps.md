# Module 37: Known Gaps and Future Roadmap Alignment

## 1. Scope Boundary Integrity
Module 37 is strictly confined to **Central Search Authorization and Permission Enforcement**. In accordance with the canonical 60-module roadmap, subsequent features belong to later designated modules.

## 2. Identified Limitations and Non-Goals for Module 37

### 2.1 Candidate and General User Search Experience (Module 38)
* **Status**: Deferred to Module 38.
* **Context**: Module 37 establishes the security and authorization boundary governing who can search candidates and what fields can be retrieved. Advanced candidate UX features, search result formatting, and specialized job seeker search flows belong to Module 38. No code from Module 38 was implemented.

### 2.2 Enterprise Search Compliance, Auditing, and Retention (Module 39)
* **Status**: Deferred to Module 39.
* **Context**: While `DefaultSearchAuthorizationService` logs security violations via SLF4J, persistent compliance audit trail storage (e.g. dedicated immutable Kafka audit topic or PostgreSQL audit tables for GDPR/SOC2 compliance) will be expanded in Module 39.

### 2.3 Live Distributed OpenSearch Cluster in CI Test Profile
* **Status**: Environment Configuration / Mocking.
* **Context**: In accordance with verified repository conventions (`@ActiveProfiles("test")`), integration tests run in a self-contained Spring Boot test context utilizing JPA repositories and mock OpenSearch client adapters. Full live cluster integration testing against a multi-node OpenSearch deployment is part of dedicated staging infrastructure environments (Module 03 / Module 47).

