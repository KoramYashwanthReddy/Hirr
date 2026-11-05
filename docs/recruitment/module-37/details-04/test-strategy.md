# Module 37: Integration Test Strategy & Verification Harness

## 1. Test Architecture & Harness Design

The integration test suite (`RecruitmentCrossServiceIntegrationTest`) validates the full recruitment platform as a cohesive modular monolith.

### Test Harness Components

- **Spring Boot Context:** Bootstrapped via `@SpringBootTest` under `@ActiveProfiles("test")`.
- **Database Engine:** Isolated in-memory H2 database (`jdbc:h2:mem:hyrrapp_test`) configured to match PostgreSQL schema conventions, ensuring zero disruption to live PostgreSQL port 5432.
- **Web Layer Simulator:** `MockMvc` configured with Spring Security filters (`apply(SecurityMockMvcConfigurers.springSecurity())`), validating real HTTP requests, filter chains, JWT decoding, tenant resolution, controller dispatch, DTO serialization, and exception handling.
- **Crypto & Identity Providers:** Real `BCryptPasswordEncoder` and `JwtTokenProvider` generating signed cryptographic tokens for each test persona.

---

## 2. Multi-Persona Test Coverage

The suite models 6 distinct enterprise roles across two isolated companies:

1. **Company Alpha Owner:** Full tenant root privileges; approves decisions, overrides, and salary exceptions.
2. **Company Alpha Recruiter:** Full operational recruiting permissions; screening, scheduling, offer authoring, document verification.
3. **Company Alpha Hiring Manager:** Reviewer and collaborator; planning rounds, reviewing candidates.
4. **Company Alpha Interviewer:** Restricted evaluator; accesses only assigned interviews and submits structured scorecards.
5. **Company Beta Recruiter:** Cross-tenant adversarial actor; used to verify strict boundary rejection.
6. **Candidate User:** Self-service applicant; discovers jobs, applies, tracks status, submits evidence, reviews/accepts offers.

---

## 3. 5-Layer Test Taxonomy

| Layer | Focus Area | Key Validations |
|-------|------------|-----------------|
| **Layer 1** | API Contracts & Routes | Path parameters, query variables, request body schemas, response payloads, status codes (200, 201, 400, 401, 403, 404). |
| **Layer 2** | Lifecycle State Machine | Full recruitment progression (`APPLIED` -> `SHORTLISTED` -> `INTERVIEW` -> `OFFER` -> `HIRED`), document verification, pre-hire confirmation. |
| **Layer 3** | Multi-Tenant Isolation | Cross-tenant rejection of analytics, documents, screening assessments, and offers. |
| **Layer 4** | Event-Driven Idempotency | Transactional outbox event capture, consumer inbox lease claiming, duplicate suppression (`ALREADY_PROCESSED`). |
| **Layer 5** | Role-Based Access Control | Candidate denied recruiter endpoints; recruiter denied unauthorized executive decision overrides. |

