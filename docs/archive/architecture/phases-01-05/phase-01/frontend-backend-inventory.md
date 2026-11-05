# Module 01: Frontend and UI Inventory Baseline

## 1. Executive Summary

This document presents a comprehensive inventory of the HirrApp frontend codebase located in `frontend/`. The frontend architecture consists of **331 HTML views**, **596 JavaScript modules**, and **296 CSS stylesheets**, written entirely in standard HTML5, CSS3, and vanilla ECMAScript (ES2022) with zero frontend framework dependencies (no React, Angular, or Vue).

The frontend is verified by **105 automated test suites** in `frontend/tests/` comprising **685 individual unit and contract tests**, achieving a 100% pass rate under Node.js 20.

---

## 2. Directory Structure and Asset Organization

```
frontend/
├── index.html                               <-- Public Landing Page
├── 401.html, 404.html, 500.html             <-- Standalone HTTP Error Pages
├── oauth-callback.html                      <-- OAuth2 Redirect Receiver
├── Dockerfile                               <-- Nginx Production Container
├── nginx.conf                               <-- Nginx Reverse Proxy & Static Asset Routing
├── package.json                             <-- Test Suite Configuration (`node --test`)
├── app/                                     <-- Authenticated Role Workspaces
│   ├── admin/                               <-- Platform Administration Portal
│   ├── common/                              <-- Shared UI Components & Navbars
│   ├── company-admin/                       <-- Company Administrator Workspace
│   ├── company-owner/                       <-- Company Ownership & Billing Portal
│   ├── hiring-manager/                      <-- Requisition & Hiring Approval Portal
│   ├── individual-poster/                   <-- Freelance & Solo Recruiter Portal
│   ├── integrations/                        <-- ATS & Calendar Integration UI
│   ├── interviewer/                         <-- Interviewer Scoring & Calendar Workspace
│   ├── onboarding/                          <-- User & Company Onboarding Flows
│   ├── recruiter/                           <-- ATS Recruiter Pipeline Workspace
│   ├── superadmin/                          <-- Super Admin Platform Control Center
│   └── user/                                <-- Candidate Career Passport & Job Tracker
├── auth/                                    <-- Public Login, Registration, OTP, Passwords
├── css/                                     <-- Global Stylesheets & CSS Design Tokens
├── js/                                      <-- Core Client Infrastructure Modules
└── tests/                                   <-- 105 Test Suites (685 Unit / Contract Tests)
```

---

## 3. Core JavaScript Infrastructure Modules

| Module Path | Primary Responsibility | Critical Invariants & Security Controls |
|:---|:---|:---|
| `frontend/js/AuthManager.js` | Token management, login session state, active company tenancy | Extracts and stores JWT in `localStorage`; attaches `Bearer <token>` to approved `/api/**` endpoints; injects `X-Company-ID` for multi-tenant requests; executes clean wipe on logout. |
| `frontend/js/HttpClient.js` | Unified fetch wrapper for backend communication | Injects `X-Correlation-ID` header on all requests; intercepts 401 Unauthenticated and triggers auth redirect; wraps responses in standard promises. |
| `frontend/js/ErrorNormalizer.js` | Client-side error scrubbing and user message formatting | Sanitizes server error responses; strictly strips SQL exceptions, Hibernate stack traces, and internal service class names before rendering to the UI. |
| `frontend/js/NotificationManager.js` | In-app notification polling and STOMP WebSocket listener | Polls `/api/v1/notifications/unread-count`; connects to `/ws/chat` for real-time notification toasts; updates badge counters. |
| `frontend/js/FormValidator.js` | Client-side HTML form validation | Enforces email formats, password complexity, required fields, and prevents duplicate button submissions during pending network requests. |

---

## 4. Role-Specific Application Portals and UI-to-API Mapping

### 4.1 Super Admin Portal (`frontend/app/superadmin/` & `frontend/app/admin/`)
- **Key Views**:
  - `frontend/app/superadmin/index.html`: Platform overview dashboard.
  - `frontend/app/superadmin/plan-builder/index.html`: Dynamic subscription plan builder.
  - `frontend/app/superadmin/feature-catalog/index.html`: Centralized feature registry.
  - `frontend/app/admin/audit-logs/index.html`: Tamper-evident cryptographic audit log viewer.
  - `frontend/app/superadmin/diagnostics/index.html`: Real-time subscription entitlement diagnostics.
- **Backend APIs Called**:
  - `GET /api/v1/superadmin/stats`: Global platform metrics.
  - `GET /api/v1/superadmin/plans`, `POST /api/v1/superadmin/plans`: Dynamic plan creation.
  - `GET /api/v1/superadmin/features`: Feature catalog inventory.
  - `GET /api/v1/governance/audit-logs`: Audit logs with HMAC chain verification.
- **Required Roles**: `ROLE_SUPER_ADMIN`.

### 4.2 Recruiter Workspace (`frontend/app/recruiter/`)
- **Key Views**:
  - `frontend/app/recruiter/index.html`: Recruiter requisition and ATS pipeline dashboard.
  - `frontend/app/recruiter/jobs/index.html`: Requisition management workspace.
  - `frontend/app/recruiter/talent-pools/index.html`: Candidate rediscovery cohorts and pools.
  - `frontend/app/recruiter/candidates/index.html`: AI candidate discovery and matching.
- **Backend APIs Called**:
  - `GET /api/v1/recruiter/jobs`: Requisitions assigned to current recruiter.
  - `POST /api/v1/jobs/{id}/duplicate`: Clean job requisition duplication contract.
  - `GET /api/v1/recommendations/candidates`: AI matching candidate feed.
  - `POST /api/v1/talent-pools`: Talent cohort creation.
- **Required Roles**: `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`.

### 4.3 Candidate Career Portal (`frontend/app/user/`)
- **Key Views**:
  - `frontend/app/user/dashboard/index.html`: Candidate home and application tracker.
  - `frontend/app/user/passport/index.html`: Reusable career passport and application kit.
  - `frontend/app/user/interview-prep/index.html`: Interview preparation library and practice tracker.
  - `frontend/app/user/career-analytics/index.html`: Application outcome analytics and salary insights.
  - `frontend/app/user/jobs/index.html`: Job search and one-click application submission.
- **Backend APIs Called**:
  - `GET /api/v1/candidate/passport`: Career passport profile data.
  - `GET /api/v1/applications/my-applications`: Active application progress.
  - `POST /api/v1/applications/submit`: Application submission with cooldown enforcement.
  - `GET /api/v1/candidate/interview-prep`: Interview prep guides and resources.
- **Required Roles**: `ROLE_CANDIDATE`.

### 4.4 Company Admin & Owner Portals (`frontend/app/company-admin/`, `frontend/app/company-owner/`)
- **Key Views**:
  - `frontend/app/company-owner/billing/index.html`: Subscription plan management and invoices.
  - `frontend/app/company-admin/team/index.html`: Team member invitations and role assignments.
  - `frontend/app/company-admin/workspace/index.html`: Company profile, branding, and domain verification.
- **Backend APIs Called**:
  - `GET /api/v1/billing/subscriptions/current`: Company subscription tier and limits.
  - `POST /api/v1/billing/checkout/session`: Razorpay/Stripe checkout initialization.
  - `GET /api/v1/companies/{id}/members`: Team member listing.
- **Required Roles**: `ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN`.

### 4.5 Hiring Manager & Interviewer Portals (`frontend/app/hiring-manager/`, `frontend/app/interviewer/`)
- **Key Views**:
  - `frontend/app/hiring-manager/requisitions/index.html`: Requisition approvals and budget review.
  - `frontend/app/interviewer/schedule/index.html`: Interview agenda and calendar integration.
  - `frontend/app/interviewer/scorecards/index.html`: Structured candidate feedback scorecards.
- **Backend APIs Called**:
  - `POST /api/v1/hiring-manager/requisitions/{id}/approve`: Requisition approval.
  - `GET /api/v1/interviews/my-schedule`: Assigned interviews.
  - `POST /api/v1/interviews/{id}/scorecard`: Evaluator scorecard submission.
- **Required Roles**: `ROLE_HIRING_MANAGER`, `ROLE_INTERVIEWER`.

---

## 5. UI Quality, Accessibility, and Design Findings

1. **Design System Consistency**:
   - The UI adheres to a clean, cohesive styling framework powered by CSS variables (`--color-primary: #0A2540`, `--color-accent: #0066CC`, `--color-background: #F8FAFC`).
   - Cards, tables, modals, and badge components share uniform border radius (`8px`) and typography scales.
2. **Empty States & Truthful Rendering**:
   - Verified across tests (`module11-company-admin-job-operations.test.mjs`, etc.): when backend APIs return empty lists, the UI renders honest empty state cards (`"No active job postings found"`) instead of generating fake mock rows.
3. **Security & XSS Prevention**:
   - User-supplied inputs (candidate names, job titles, comments) pass through `escapeHtml()` prior to DOM insertion, mitigating cross-site scripting risks.
4. **Responsive & Mobile Viewport**:
   - Layouts utilize CSS Flexbox and Grid with `@media (max-width: 768px)` breakpoints ensuring full usability on tablet and mobile viewports.
5. **Accessibility (a11y)**:
   - Form inputs include explicit `<label for="...">` associations.
   - Status badges use high-contrast color pairings conforming to WCAG AA guidelines.
   - Modals support `Esc` key dismissal and retain focus trapping.

