# HirrApp Module 45: Frontend & API Integration Acceptance Report

## 1. Frontend Architecture & Technology Baseline

HirrApp's frontend architecture is implemented in standard HTML5, modern CSS3 (featuring custom CSS variables, flexbox, and CSS grid), and modular Vanilla JavaScript (ES2022 modules).

It operates with zero external JS frameworks (no React, Angular, or Vue) to ensure near-instant page load speeds, tiny bandwidth footprints, and zero npm client-side dependency bloat.

---

## 2. Candidate Workspace & Applications Experience

Following user feedback and the Module 44/45 refinements, the candidate application tracking experience provides two complementary view modes:

### 2.1 In-Page Slide-Over Drawer ("Quick View")

* **Location:** Integrated directly into [applications.html](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/applications/applications.html) and [applications.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/applications/applications.js).
* **Trigger:** Clicking the **Quick View** button on any application row.
* **UX Capabilities:**
  - Smooth animated slide-over panel with blurred backdrop.
  - Company avatar initial with gradient background.
  - Interactive 5-stage recruitment journey stepper (`Applied` &rarr; `Screening` &rarr; `Interview` &rarr; `Offer` &rarr; `Hired`) with dynamic checkmark indicators.
  - Job & submission snapshot grid (Application ID, Pipeline Stage, Applied Timestamp, Employment Type, Work Location, Salary Range).
  - Attached Resume Document card with verified document ID and direct download button.
  - Humanized screening questionnaire answers: raw snake_case keys are translated into natural English questions with styled `Yes`/`No` badges and clickable email/phone links.
  - Voluntary withdrawal button with double-confirmation prompt and reason capture.
  - Header deep-link button (`Open in Dedicated Page ↗`) allowing immediate transition to the full standalone view.

### 2.2 Dedicated Full Page Application View

* **Location:** [application-detail.html](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/applications/application-detail.html) and [application-detail.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/applications/application-detail.js).
* **Trigger:** Clicking **Full Page ↗** or deep-linking to `/app/user/applications/application-detail.html?id=361`.
* **UX Capabilities:**
  - Integrated candidate topbar and footer layout.
  - Breadcrumb navigation (`Home / My Applications / Software Engineer (Google)`).
  - Prominent hero banner with role title, status badge, and direct "View Job Posting" link.
  - Two-column responsive card layout: left column contains conditional next-steps banner (e.g. interview schedule alert or offer letter alert), status stepper, resume card, and questionnaire responses; right column houses metadata and quick actions.

---

## 3. API Client & Communication Layer

All frontend workspaces communicate with Spring Boot REST controllers through a centralized, production-grade client:

* **Core Client:** [`HttpClient.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/js/api/http-client.js).
* **Correlation Tracking:** Injects `X-Correlation-ID` header into every outbound fetch request (`hirr-{timestamp}-{random}`).
* **JWT Lifecycle:** Automatically attaches `Authorization: Bearer <token>` from secure storage; intercepts HTTP 401 Unauthorized to trigger single-flight token refresh before re-executing failed requests.
* **Error Normalization:** Converts API response structures (`ApiResponse<T>`) and backend error payloads into standardized UI error toasts.
* **Cache Invalidation:** Cache-busting query strings (`?v=2.1`) applied to `<script type="module">` and `<link rel="stylesheet">` tags in HTML heads to eliminate browser caching of legacy prototypes.

