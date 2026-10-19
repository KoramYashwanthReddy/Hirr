# HirrApp Subscription Platform — Frontend Architecture & Integration

**Document Version:** 1.0.0  
**Module:** Module 01 — Subscription Platform Architecture & Existing-System Reconciliation  
**Frontend Stack:** Vanilla ES6+ JavaScript, Semantic HTML5, CSS3 Custom Properties (Dark/Light Design System)  

---

## 1. Frontend Architecture & Page Registry

The HirrApp subscription frontend follows a modular, server-rendered and single-page-app hybrid model using vanilla web standards for performance, instant rendering, and zero build tool bloat.

### Frontend Page Inventory

| View / Page | File Path | Route / Context | API Dependencies | Authorization Level | Status |
|---|---|---|---|---|---|
| **Super Admin Billing Console** | `src/main/resources/static/app/superadmin/billing/index.html` | `/app/superadmin/billing/` | `/api/super-admin/billing/**` | `ROLE_ADMIN`, `ROLE_SUPER_ADMIN` | **COMPLETE** |
| **Super Admin API Client** | `src/main/resources/static/app/superadmin/billing/api.js` | JS module | `fetch` with Bearer token | Authenticated Admin | **COMPLETE** |
| **Super Admin UI Script** | `src/main/resources/static/app/superadmin/billing/script.js` | JS module | `BillingAPI` | Authenticated Admin | **COMPLETE** |
| **Public Pricing Page** | `src/main/resources/static/landing/pricing/index.html` | `/landing/pricing/` | `/api/v1/plans` | Public (Unauthenticated) | **PARTIAL** |
| **Company Owner Subscription** | `src/main/resources/static/app/company-owner/business/subscription-billing/` | `/app/company-owner/business/subscription-billing/` | `/api/company/{id}/subscription` | `ROLE_COMPANY_OWNER` | **PARTIAL** |
| **Company Invoices** | `src/main/resources/static/app/company-owner/business/invoices/` | `/app/company-owner/business/invoices/` | `/api/company/{id}/invoices` | `ROLE_COMPANY_OWNER` | **PARTIAL** |

---

## 2. Integrated Architecture-Status Interface (Module 01)

In compliance with Phase H and Requirement 13 of Module 01, a live **Architecture & Reconciliation Status Interface** has been integrated directly into the Super Admin Billing console.

### Location & Integration Details
* **UI File:** `src/main/resources/static/app/superadmin/billing/index.html`
* **Navigation Trigger:** `<button class="sa-top-tab" data-top-tab="architecture">Architecture & Reconciliation</button>`
* **Container Element:** `<div class="sa-tab-pane" id="pane-architecture">`
* **Backend Endpoint:** `GET /api/super-admin/billing/architecture-status`
* **API Client Method:** `window.BillingAPI.fetchArchitectureStatus()` in `api.js`
* **Controller:** `SuperAdminBillingController.getArchitectureStatus()`

### Visual Components & Information Displayed

1. **Header & Status Badge:**
   * Title: *Subscription Platform Architecture & Reconciliation*
   * Green status pill: **Module 01 Verified**
   * Description of domain boundaries, fail-closed security, and 60-module roadmap.

2. **Top Executive KPI Cards (6 Grid Tiles):**
   * **Module Status:** `VERIFIED` (Module 01 Complete)
   * **Subsystem Health:** `RECONCILED` (9 Logical Domains Active)
   * **Security Posture:** `FAIL-CLOSED` (SEC-01 Guard Active)
   * **Database Integrity:** `10 Tables` (PostgreSQL / JPA Sync)
   * **Test Verification:** `12 / 12 Suites` (49 Tests Passing)
   * **Roadmap Progress:** `1 / 60 Modules` (Next: Module 02)

3. **Two-Column Reconciliation Dashboard:**
   * **Left Column:** Live status list of all 9 logical domain boundaries (Catalog, Lifecycle, Payment Processing, Financial Records, Entitlements, Enterprise, Security, Infrastructure, Operational Visibility).
   * **Right Column:**
     * Security Posture & Fail-Closed Protection (SEC-01 Active, Webhook fail-closed active, RBAC enforced, secrets masked).
     * Database Architecture & Table Inventory (Live row counts across all 10 billing tables: `billing_subscription_plans`, `billing_subscriptions`, `billing_payment_transactions`, `billing_invoices`, `billing_refunds`, `billing_addon_products`, `billing_addon_purchases`, `billing_credit_ledger`, `billing_settings`, `billing_audit_logs`).

4. **60-Module Roadmap Progress Strip:**
   * Visual progress bar displaying 1.67% completion (Module 01 verified).
   * Pointer to current module and immediate next module (Module 02: Subscription Domain Model & Aggregate Design).
   * Direct references to `docs/subscription/subscription-module-registry.json` and `MODULE_01_IMPLEMENTATION_REPORT.md`.

---

## 3. Security, State & Local Storage Governance

* **Authentication Token Management:** Tokens are retrieved strictly from `localStorage.getItem('hyrr_access_token')` and transmitted via HTTP `Authorization: Bearer <token>` headers.
* **Sensitive Data Redaction:** Raw provider secrets, webhook secrets, and customer payment details are never displayed or stored in frontend DOM elements.
* **Fallback Safety:** If an API endpoint is unreachable or returns HTTP 403/500, the UI gracefully warns to the console and renders empty or fallback states rather than throwing unhandled runtime exceptions.
* **Non-Authoritative Browser Client:** The browser UI never calculates prices or confirms payment status locally; all state is authoritative from the Spring Boot backend.
