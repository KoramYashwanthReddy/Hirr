# HirrApp Module 27 — Plan Builder & Super Admin UI Integration

## 1. User Interface Architecture

The Super Admin Plan Builder interface is located under `/frontend/app/superadmin/plan-builder/` and implemented strictly using **HTML5, CSS3, and Vanilla JavaScript**. It complies with HirrApp's architectural restriction prohibiting client-side Single-Page Application (SPA) frameworks like React, Angular, or Vue.

### Component Structure
```
frontend/app/superadmin/plan-builder/
├── index.html            # Main structure, audience tabs, plan cards, domain feature grids
├── plan-builder.css      # Responsive styles, status pill tags, warning callouts, diff views
├── plan-builder.api.js   # Secure REST client for catalog, builder, governance, & evaluation
└── plan-builder.js       # Dynamic DOM state machine, live dependency resolution & event handlers
```

---

## 2. Dynamic Checkbox State Machine & Interaction Flows

When an administrator configures features for a subscription plan:

```mermaid
sequenceDiagram
    autonumber
    actor Admin as Super Administrator
    participant UI as plan-builder.js
    participant API as plan-builder.api.js
    participant Backend as SuperAdminPlanBuilderController
    participant Engine as FeatureDependencyValidationEngine

    Admin->>UI: Selects Feature Checkbox (e.g., OFFER_MANAGEMENT)
    UI->>API: getCascadingDependencies("OFFER_MANAGEMENT")
    API->>Backend: GET /api/v1/superadmin/subscription/catalog/dependencies/cascading
    Backend->>Engine: resolveCascadingDependencies("OFFER_MANAGEMENT", catalog)
    Engine-->>Backend: [HIRING_DECISION_WORKFLOW, INTERVIEW_EVALUATION_SCORECARDS, INTERVIEW_SCHEDULING, APPLICATION_PIPELINE]
    Backend-->>API: 200 OK (List of Required Features)
    API-->>UI: Dependency Keys
    UI->>Admin: Automatically checks all 4 prerequisite boxes with highlight notification

    Admin->>UI: Deselects Feature Checkbox (e.g., INTERVIEW_SCHEDULING)
    UI->>API: getDependentFeatures("INTERVIEW_SCHEDULING")
    API->>Backend: GET /api/v1/superadmin/subscription/catalog/dependencies/dependents
    Backend->>Engine: resolveDependents("INTERVIEW_SCHEDULING", enabledFeatures, catalog)
    Engine-->>Backend: [INTERVIEW_EVALUATION_SCORECARDS, HIRING_DECISION_WORKFLOW, OFFER_MANAGEMENT]
    Backend-->>API: 200 OK (List of Impacted Dependents)
    API-->>UI: Dependent Keys
    UI->>Admin: Displays Confirmation Dialog: "Disabling will also disable 3 dependent features. Proceed?"
    Admin->>UI: Confirms
    UI->>UI: Cascades uncheck across all 3 dependents & updates unsaved bar

    Admin->>UI: Clicks "Review Changes"
    UI->>API: reviewConfigurationChanges(planId, draftConfig)
    API->>Backend: POST /api/v1/superadmin/subscription/plan-builder/plans/{planId}/review
    Backend-->>API: 200 OK (PlanConfigurationReviewDto with diff table & validation state)
    API-->>UI: Diff Payload
    UI->>Admin: Opens Review Modal displaying Added, Removed, and Limit Change records
```

---

## 3. Mandatory Platform Capability Protections

Features classified as `CORE` or marked with `isMandatory = true` (specifically `APPLICATION_PIPELINE`):
* Render with a permanently locked disabled checkbox (`disabled="disabled" title="Mandatory platform capability cannot be disabled"`).
* Display a distinctive gold `MANDATORY` badge.
* Are rejected with `400 Bad Request` if an administrator sends a crafted payload attempting `enabled: false`.

---

## 4. Unsaved State Tracking & Keyboard Shortcuts

* **Unsaved Changes Bar:** Appears fixed at the top of the workspace whenever `draftConfig` deviates from `originalConfig`, displaying the count of pending adjustments, a "Reset to Published" button, and a "Review & Save" button.
* **Navigation Warning:** Binds `window.addEventListener('beforeunload', ...)` when dirty state is active.
* **Keyboard Accessibility:** Fully accessible via tab index, arrow keys, and keyboard shortcuts (`Ctrl+S` to review, `Escape` to close modals).

