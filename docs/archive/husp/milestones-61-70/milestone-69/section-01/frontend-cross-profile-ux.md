# HUSP Module 69 — Frontend Cross-Profile Comparison UX

## 1. Overview and Design Principles

The frontend user experience for **Cross-Profile Skill and Competency Matching** (Module 69) delivers an interactive, explainable, and multi-candidate comparative interface embedded within the core search workflow (`search.html`, `search.css`, `search.js`, and `search.api.js`).

### Design Principles:
1. **Zero Disruption to Existing Search**: Works directly on top of people search results from Modules 61–68 without page reload or resetting filters.
2. **Deterministic Visual Encoding**: All comparisons are color-coded and clearly badged (Shared, Unique, Complementary, Missing) without ambiguous symbols or uncalibrated percentage bars.
3. **Strict Cohort Bounds Enforcement**: Supports selection cohorts between 2 and 10 candidates. UI controls dynamically reflect bounds with disable states and clear counter pills.
4. **Accessible and Keyboard Navigable**: Full WAI-ARIA role adherence (`role="dialog"`, `role="region"`, `role="status"`), focus trapping, and keyboard escape handling.

---

## 2. Component Hierarchy and DOM Architecture

```text
search.html
├── #srch-compare-bar (Floating Action Dock)
│   ├── .srch-cb-indicator (Selection badge & counter: "X candidates selected")
│   ├── #srch-cb-avatars (Dynamic micro-avatar stack of cohort)
│   ├── #srch-cb-compare-btn (Primary action button: "⚖️ Compare Profiles")
│   └── #srch-cb-clear-btn (Dismiss/Clear selection action)
│
├── Search Results List (.srch-people-grid)
│   └── .srch-card (Candidate Search Card)
│       ├── .srch-cand-select-cb (Checkbox for multi-selection cohort)
│       └── .srch-cp-trigger-btn (Quick Compare action button)
│
└── #srch-cross-profile-modal (Interactive Comparison Modal)
    └── .srch-modal-dialog
        ├── .srch-modal-header (Title, Cohort chips, Close button)
        ├── #srch-cp-stat-grid (4 Top-Level Metric Summary Cards)
        │   ├── Shared Skills Count Card
        │   ├── Unique Skills Count Card
        │   ├── Complementary Pairs Count Card
        │   └── Competency Coverage Rate Card
        ├── .srch-cp-tabs (Category Navigation Tabs)
        │   ├── All Skills Tab
        │   ├── Shared Only Tab
        │   ├── Competencies Tab
        │   └── Candidate Breakdowns Tab
        ├── #srch-cp-matrix-table (Dynamic Multi-Candidate Comparison Matrix)
        │   ├── thead: [Skill Name, Category, Status, Candidate 1, Candidate 2, ...]
        │   └── tbody: Color-coded rows with deterministic presence/absence badges
        ├── #srch-cp-competency-list (Competency Coverage Breakdown)
        ├── #srch-cp-candidate-cards (Individual Cohort Candidate Skill Breakdowns)
        └── .srch-modal-footer (Export, Refresh, and Dismiss actions)
```

---

## 3. Interactive State Machine

```mermaid
stateDiagram-v2
    [*] --> Idle: Search results loaded
    Idle --> 1_Selected: User checks 1 candidate
    1_Selected --> Idle: User unchecks candidate
    1_Selected --> Cohort_Active: User checks 2nd candidate
    Cohort_Active --> Cohort_Active: User checks 3rd-10th candidate (Compare Dock updates)
    Cohort_Active --> 1_Selected: User unchecks until 1 remains
    Cohort_Active --> Modal_Open: User clicks "⚖️ Compare Profiles"
    Modal_Open --> Modal_Loading: API Request dispatched
    Modal_Loading --> Modal_Rendered: API Response 200 OK
    Modal_Loading --> Modal_Error: API Error (400/403/500)
    Modal_Rendered --> Modal_Open: Tab switching (Matrix, Competencies, Candidates)
    Modal_Open --> Cohort_Active: Modal closed (Esc, Backdrop, Close button)
    Cohort_Active --> Idle: User clicks "Clear Selection"
```

---

## 4. CSS Styling and Status Badges

In `search.css`, distinct badges and colors are defined to ensure instant visual clarity:

```css
/* Status Pills for Cross-Profile Matrix */
.srch-cp-status-pill {
    display: inline-flex;
    align-items: center;
    padding: 3px 8px;
    border-radius: 9999px;
    font-size: 0.75rem;
    font-weight: 600;
    text-transform: uppercase;
}

.srch-cp-pill-shared {
    background-color: #e6f4ea;
    color: #137333;
    border: 1px solid #ceead6;
}

.srch-cp-pill-unique {
    background-color: #e8f0fe;
    color: #1a73e8;
    border: 1px solid #d2e3fc;
}

.srch-cp-pill-comp {
    background-color: #fef7e0;
    color: #b06000;
    border: 1px solid #feefc3;
}

.srch-cp-pill-missing {
    background-color: #fce8e6;
    color: #c5221f;
    border: 1px solid #fad2cf;
}
```

---

## 5. Accessibility (WAI-ARIA) Compliance

1. **Role Definition**: `#srch-cross-profile-modal` is declared with `role="dialog"`, `aria-modal="true"`, and `aria-labelledby="srch-cp-modal-title"`.
2. **Keyboard Trapping**: Tab cycles strictly within the modal boundary while active.
3. **Esc Key Dismissal**: Pressing `Escape` dispatches `closeCrossProfileModal()`, restoring focus to the originating trigger element.
4. **Live Regions**: `#srch-compare-bar` contains an `aria-live="polite"` badge announcing cohort count changes for screen reader users without interrupting navigation.
5. **Color Contrast**: All text-to-background combinations meet or exceed WCAG 2.1 AA requirement (minimum 4.5:1 ratio).

