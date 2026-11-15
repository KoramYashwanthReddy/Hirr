# HirrApp Module 131 — Architectural Implementation & Traceability Map
## Enterprise Accessibility Compliance & Inclusive User Experience Verification

---

### 1. Executive Summary & Repository Reality
- **System:** HirrApp Ultimate Enterprise Support Platform
- **Phase:** Phase 27 — *Frontend Excellence, User Experience & Inclusive Design*
- **Module:** 131 of 135 — *Enterprise Accessibility Compliance & Inclusive User Experience Verification*
- **Platform Architecture:** Modular Monolith / Java 21 LTS / Spring Boot 3.x / PostgreSQL 16
- **Frontend Stack Reality:**
  - Vanilla HTML5, CSS3, Modern JavaScript (ES6+), zero heavy framework dependencies (no React, Angular, or Tailwind).
  - Multi-portal architecture: Candidate Portal, Recruiter Console, Company Owner Management, Support SRE Console.
  - Native semantic elements (`<header>`, `<nav>`, `<main>`, `<aside>`, `<footer>`, `<dialog>`, `<button>`).
  - Strict compliance target: **WCAG 2.2 Level AA** across Perceivable, Operable, Understandable, and Robust principles.
  - Evidence-based auditing: Clear distinction between automated DOM checks and manual assistive technology evaluations.

---

### 2. WCAG 2.2 Level AA Principles & Traceability Matrix

| Principle | Guideline & Criterion | Level | Invariant | Description & Scope | Verification Method |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Perceivable** | **1.1.1 Non-text Content** | A | `INV-A11Y-04` | All informative images have descriptive `alt` text; decorative icons/graphics specify `alt=""` and `aria-hidden="true"`. | Automated DOM scan + NVDA inspection |
| **Perceivable** | **1.3.1 Info and Relationships** | A | `INV-A11Y-01` | Structural landmark regions (`header`, `nav`, `main`, `footer`), single `<h1>` per view, hierarchical headings without level skipping. | Heading hierarchy linter |
| **Perceivable** | **1.4.3 Contrast (Minimum)** | AA | `INV-A11Y-06` | Text contrast ratio ≥ 4.5:1 for standard text (< 18pt), ≥ 3:1 for large text (≥ 18pt or ≥ 14pt bold). High contrast theme provides ≥ 7:1. | Automated color contrast analyzer |
| **Perceivable** | **1.4.10 Reflow** | AA | `INV-A11Y-06` | Responsive layouts reflow cleanly at 400% zoom (320px CSS width equivalent) without 2D scrolling or text truncation. | Responsive viewport test suite |
| **Perceivable** | **1.4.11 Non-text Contrast** | AA | `INV-A11Y-06` | Interactive UI component borders, states, and graphical elements maintain ≥ 3:1 contrast against adjacent background. | Component border & state audit |
| **Operable** | **2.1.1 Keyboard** | A | `INV-A11Y-02` | All interactive functionality operable via Tab, Shift+Tab, Enter, Space, Arrow keys, and Escape without requiring mouse clicks. | Keyboard-only traversal suite |
| **Operable** | **2.1.2 No Keyboard Trap** | A | `INV-A11Y-02` | Keyboard focus can never be trapped permanently in any component. Normal page flow transitions smoothly; dialogs trap focus only when open. | Focus trap detector |
| **Operable** | **2.4.1 Bypass Blocks** | A | `INV-A11Y-01` | Skip-to-content links (`.skip-link`) present at start of every view, visible on focus, skipping repetitive navigation. | Tab key simulation test |
| **Operable** | **2.4.3 Focus Order** | A | `INV-A11Y-02` | Sequential focus order follows logical visual and reading sequence preserving context and meaning. | Tab order sequence validation |
| **Operable** | **2.4.7 Focus Visible** | AA | `INV-A11Y-03` | Prominent, high-contrast focus rings (`:focus-visible` with minimum 2px solid ring, 2px offset, ≥ 3:1 contrast ratio). | CSS focus outline verification |
| **Operable** | **2.5.8 Target Size (Minimum)** | AA | `INV-A11Y-06` | Touch and pointer interactive target areas maintain minimum 24x24px (WCAG 2.2 AA) and 44x44px for primary mobile touch targets. | Computed bounding rect inspection |
| **Understandable**| **3.3.1 Error Identification** | A | `INV-A11Y-05` | Form errors explicitly identify erroneous fields with clear text descriptions, not relying on color alone. | Automated form validation audit |
| **Understandable**| **3.3.2 Labels or Instructions** | A | `INV-A11Y-04` | Every form field programmatically linked to `<label for="...">` or accessible name with clear placeholder/instructions. | Label association scanner |
| **Understandable**| **3.3.3 Error Suggestion** | AA | `INV-A11Y-05` | Input errors provide actionable remediation guidance programmatically linked via `aria-describedby`. | Error message analyzer |
| **Robust** | **4.1.2 Name, Role, Value** | A | `INV-A11Y-04` | All custom interactive components expose appropriate ARIA roles (`role="dialog"`, `role="tab"`, etc.) and states (`aria-expanded`, `aria-selected`). | Accessibility tree inspection |
| **Robust** | **4.1.3 Status Messages** | AA | `INV-A11Y-05` | Dynamic updates, alerts, and asynchronous toasts announce changes to screen readers via `aria-live="polite"` or `role="alert"`. | Live region listener verification |

---

### 3. Core Architectural Invariants

1. **`INV-A11Y-01` — Semantic HTML & Landmark Hierarchy:**
   - Every page must contain exactly one `<header>`, `<nav>`, `<main>`, and `<footer>` or appropriate landmark roles.
   - Each page must have exactly one `<h1>`. Subsections must follow `<h2>`, `<h3>` monotonically without jumping levels (e.g., `<h1>` followed directly by `<h3>` is strictly prohibited).
2. **`INV-A11Y-02` — Keyboard-Only Operability & No Keyboard Traps:**
   - Standard navigation never traps focus. All modals must trap keyboard navigation within the modal when open and release it on close.
   - Escape key must close open modals, popovers, and menus.
3. **`INV-A11Y-03` — Visible Focus & Dialog Trapping/Restoration:**
   - `:focus-visible` must display a minimum 2px solid outline with 2px offset.
   - Opening a dialog stores `document.activeElement`; closing the dialog immediately restores focus to the original trigger element.
4. **`INV-A11Y-04` — Programmatic Labels & Accessible Names:**
   - No interactive button or link may be nameless. Icon-only buttons must provide `aria-label` or `.sr-only` text.
   - Form inputs must have an associated `<label for="...">` or `aria-label`.
5. **`INV-A11Y-05` — Accessible Form Validation & Error Associations:**
   - Erroneous fields must set `aria-invalid="true"` and `aria-describedby="<id>-error"`.
   - Error summaries must use `role="alert"` or `aria-live="assertive"` so screen reader users are immediately informed.
6. **`INV-A11Y-06` — Color Contrast & Text Scaling/Reflow:**
   - Minimum 4.5:1 contrast for normal text and 3:1 for large text / graphical borders.
   - User-selectable themes (`high-contrast`, `inverted-contrast`) and text scales (`100%`, `125%`, `150%`, `200%`) without horizontal scrolling at 320px viewport.
7. **`INV-A11Y-07` — Reduced Motion & Cognitive Predictability:**
   - Animations respect `prefers-reduced-motion: reduce` by setting durations to zero or using immediate transitions.
   - Destructive actions (deletions, rollbacks, terminations) require explicit confirmation dialogs.
8. **`INV-A11Y-08` — Auditor Zero-Mutation Guard & Cryptographic Audit Ledger:**
   - `ROLE_SUPPORT_AUDITOR` is strictly read-only. Attempts to run audits, update issues, apply remediations, or change system preferences yield HTTP 403 Forbidden.
   - Every state transition produces a cryptographically verified SHA-256 entry in `app_accessibility_audit_ledger`.

---

### 4. Shared Accessibility Core Components

- **CSS Engine (`frontend/css/accessibility.css`):**
  - Skip Links: `.skip-link` positioned at `-999px` offscreen, translating to top-left on focus.
  - Focus Ring: High-contrast `:focus-visible` with 3px solid outline and offset.
  - High Contrast Mode: `[data-a11y-contrast="high"]` with true black `#000000` background, pure white `#ffffff` text, neon amber `#fbbf24` highlights, and high-contrast borders.
  - Inverted Contrast Mode: `[data-a11y-contrast="inverted"]`.
  - Fluid Scaled Typography: `[data-a11y-text-scale="125"]`, `[data-a11y-text-scale="150"]`, `[data-a11y-text-scale="200"]`.
  - Motion Reduction: `@media (prefers-reduced-motion: reduce)` & `[data-a11y-motion="reduced"]`.
  - Touch Target Guard: Minimum `44px x 44px` for touch targets and `24px x 24px` for pointer elements.
  - Screen Reader Utilities: `.sr-only`, `.sr-only-focusable`.

- **JavaScript Accessibility Engine (`frontend/js/accessibility.js`):**
  - Modal Focus Trapping: `trapFocus(dialogEl)` capturing `Tab` and `Shift+Tab`.
  - Trigger Focus Restoration: `openModal(modalId, triggerEl)` and `closeModal(modalId)`.
  - Screen Reader Announcer: `announceStatus(message, priority = 'polite')` via dedicated live regions.
  - Preferences Engine: LocalStorage + Backend API persistence for user accessibility preferences.
  - Client-Side Accessibility Scanner: Rapid DOM evaluator checking headings, labels, image alts, and contrast heuristics.

---

### 5. Backend Service & Security Architecture

- **Endpoints (`/api/v1/support/accessibility`):**
  - `GET /summary` — KPI counts, compliance score, open issues breakdown.
  - `GET /catalog` — WCAG 2.2 criteria and invariant metadata.
  - `GET /rules` — Audit rules inventory.
  - `GET /rules/{ruleId}` — Specific rule details.
  - `GET /evaluations` — List audit scan evaluations.
  - `GET /evaluations/{evaluationId}` — Specific evaluation with rule results.
  - `POST /evaluations/scan` — Trigger automated or assistive scan.
  - `GET /issues` — Filterable issue register.
  - `GET /issues/{issueId}` — Specific accessibility issue.
  - `POST /issues` — Create manual accessibility issue.
  - `PUT /issues/{issueId}/remediate` — Apply remediation guidance.
  - `PUT /issues/{issueId}/verify` — Verify and close issue.
  - `GET /preferences/{username}` — Retrieve user accessibility preferences.
  - `POST /preferences` — Save user accessibility preferences.
  - `GET /audit-ledger` — Cryptographic ledger audit log.

