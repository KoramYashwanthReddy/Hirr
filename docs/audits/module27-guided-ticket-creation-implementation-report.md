# Module 27 — Role-Aware Support Request Creation & Guided Issue Reporting Implementation Report

## Executive Summary
Module 27 delivers a role-aware, multi-step guided support request creation engine for HirrApp's Enterprise Support System. Operating as Phase 6, Module 2 of 5 in the frozen 120-module roadmap, it provides dynamic issue classification discovery, customer-reported urgency and impact, category-specific custom fields, strict role-based severity protection, tenant company scope validation, and duplicate-submission prevention via durable idempotency.

---

## Deliverables & Architecture Overview

### 1. Architecture Catalog
- **Catalog Resource**: [guided-ticket-creation-catalog.json](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/architecture/guided-ticket-creation-catalog.json)
- Outlines the 5-step guided reporting workflow, server-authoritative requester resolution, customer privilege bounds, and SHA-256 idempotency deduplication.

### 2. DTO Models
- [GuidedTicketFormConfigDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/ticket/creation/dto/GuidedTicketFormConfigDto.java): Dynamic form initialization model containing requester identity, authorized company scopes, selectable active categories, subcategories, tags, and custom fields.
- [GuidedTicketSubmissionRequest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/ticket/creation/dto/GuidedTicketSubmissionRequest.java): Input payload capturing issue details, taxonomy IDs, custom fields, customer-reported urgency/impact, and idempotency key.
- [GuidedTicketSubmissionResponse.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/ticket/creation/dto/GuidedTicketSubmissionResponse.java): Response carrying the confirmed canonical ticket reference, status, priority, and `idempotentReplay` flag.

### 3. Backend Service & Controller
- [GuidedTicketCreationService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/ticket/creation/service/GuidedTicketCreationService.java) & [GuidedTicketCreationServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/ticket/creation/service/impl/GuidedTicketCreationServiceImpl.java):
  - Resolves requester identity server-side from security context.
  - Enforces tenant isolation: validates company membership against team scopes and known tenant registries.
  - Role-aware authorization: rejects customer attempts to set authoritative defect severities (`SEV_1`-`SEV_4`).
  - Idempotency support: integrates with `IdempotencyService` and includes an in-memory fallback guard.
  - Integrates with `SupportTicketService` (canonical ticket creation), `TicketClassificationService` (categories/tags/custom fields), and `TicketPriorityClassificationService` (priority recommendations).
- [GuidedTicketCreationController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/ticket/creation/controller/GuidedTicketCreationController.java):
  - Exposes `GET /configuration`, `GET /custom-fields`, and `POST /guided-submit`.
- [SecurityConfig.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/SecurityConfig.java):
  - Configured with `.requestMatchers("/api/v1/support/ticket-requests/**").authenticated()`.

### 4. Frontend Guided Reporting Wizard
- [guided-ticket-creation.api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/user/help/guided-ticket-creation.api.js): API client supporting dynamic form config retrieval, category-driven custom field loading, and idempotent submission with `Idempotency-Key` header.
- [help.html](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/user/help/help.html):
  - 5-step modal workflow:
    - Step 1: Account Context (Personal vs Organization).
    - Step 2: Issue Category & Subcategory.
    - Step 3: Subject & Description.
    - Step 4: Urgency, Impact & Dynamic Category Custom Fields.
    - Step 5: Review Summary.
    - Confirmation: Real ticket reference display.
  - Stepper progress bar and step indicator.
- [help.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/app/user/help/help.js):
  - Step navigation, dynamic validation, review step synchronization, and duplicate-click prevention.

---

## Test Verification

1. **Frontend Governance Tests**:
   - `node --test frontend/tests/guided-ticket-creation-governance.test.mjs`: **4/4 passed (100% Green)**.
   - `node --test frontend/tests/customer-support-portal-governance.test.mjs`: **4/4 passed (100% Green)**.
2. **Module 27 Java Tests**:
   - `GuidedTicketCreationServiceTest`: **4/4 passed (100% Green)**.
   - `GuidedTicketCreationControllerTest`: **2/2 passed (100% Green)**.
3. **Full Support Regression Suite**:
   - `mvn test "-Dtest=com.hyrrapp.modules.support.**.*Test"`
   - **354/354 tests passed (100% Green)** with zero failures across all 27 support modules.

---

## Roadmap Scope Compliance
- **Module 27 is complete and verified**.
- **Module 28 was NOT started**, adhering to the frozen roadmap constraints.

