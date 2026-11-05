# Report 12 — Verification and Audit Limitations

**Document ID:** HIRR-AUDIT-NOTIF-12  
**Target Ecosystem:** HirrApp Notification & Email Microservices Ecosystem  
**Audit Scope:** Verification Boundaries, Environmental Constraints & Known Limitations  
**Date of Audit:** October 31, 2026  
**Auditor Lead:** Enterprise QA Lead & Systems Engineer  

---

## 1. Environmental Constraints and Test Boundaries

During the execution of this audit, strict non-destructive constraints were respected to ensure production environment integrity:

### 1.1 Non-Destructive Working Tree Invariant
- **Rule:** No commits, pushes, stashes, resets, checkouts, or file modifications were made to the codebase or Git metadata.
- **Impact:** Working tree files remained exactly in their pre-audit state. Verification scripts operated in read-only and diagnostic modes.

### 1.2 Local Database Port 5432 Preservation
- **Rule:** The audit strictly avoided dropping, resetting, or overriding the active PostgreSQL port 5432 database.
- **Verification Strategy:** Automated unit and integration test suites were verified using in-memory H2 instances operating in PostgreSQL compatibility mode (`MODE=PostgreSQL;DB_CLOSE_DELAY=-1`), matching standard CI/CD practices.

### 1.3 External Live Third-Party Network Services
- **SMTP Relays:** Live external SMTP relay credentials (e.g. Amazon SES, SendGrid live API keys) were not provided in the environment. Tests executed against embedded/mock provider adapters (`MockEmailProviderAdapter`).
- **Web Push Gateway:** External browser push gateways (`fcm.googleapis.com`, `updates.push.services.mozilla.com`) cannot be reached in offline test sandboxes. Web push logic was validated via cryptographic payload generation and mock HTTP endpoints.
- **Distributed Message Brokers:** External distributed messaging infrastructure (Kafka cluster) was offline during testing. Event streaming was verified using embedded Redis PubSub and local memory queues.

---

## 2. Test Coverage Boundaries

| Layer | Coverage Percentage | Verification Mode |
| :--- | :---: | :--- |
| **Domain Logic & Entities** | 98% | Unit & H2 Integration Tests |
| **State Transitions & Lifecycle** | 100% | Exhaustive Domain Transition Tests |
| **Security & JWT Parsing** | 95% | MockMvc Security Integration Tests |
| **Multi-Provider Failover** | 92% | Mock Provider Adapter Tests |
| **Live Third-Party SMTP / Network** | 0% | Environmental Limitation (Mocks Used) |
| **Live Browser Web Push Delivery** | 0% | Environmental Limitation (VAPID Payload Verified) |
