# HUSP Module 70 — Frontend Comparison & Evaluation UX

## 1. Overview and Design System

The frontend interface for **Recruitment Search Result Comparison and Evaluation** is integrated into `search.html`, `search.css`, and `search.js` without altering unrelated search domains.

### User Flow:
1. **Search & Multi-Selection**: The recruiter executes candidate search. Each candidate card displays a selection checkbox (`.srch-cand-select-cb`).
2. **Floating Comparison Bar (`#srch-compare-bar`)**: When $\ge 2$ candidates are checked, the dock surfaces showing candidate avatar chips and two actions:
   - `⚖️ Compare Profiles` (Module 69 Cross-Profile Overlap)
   - `📊 Evaluate Against Job` (Module 70 Full 7-Dimension Requisition Evaluation)
3. **Evaluation Modal (`#srch-comparison-eval-modal`)**: Clicking "📊 Evaluate Against Job" opens the full comparative evaluation modal.
4. **Interactive Tab Panels**:
   - **📊 Side-by-Side Matrix**: Displays the complete evaluation table across all 7 dimensions.
   - **💡 Comparative Insights**: Highlights shared strengths, unique differentiators, common gaps, and experience leaders.
   - **👥 Candidate Breakdown**: Displays detailed candidate strength/gap cards.
   - **📁 Saved Snapshots**: Lists previously saved comparisons with one-click reload or deletion.
5. **Persistence and Export**:
   - `💾 Save Snapshot`: Opens dialog to name and persist the comparison.
   - `📥 Export CSV`: Downloads an RFC-4180 compliant CSV file for offline sharing.

---

## 2. DOM Architecture

```text
search.html
├── #srch-compare-bar (Floating Dock)
│   ├── #srch-compare-count-text ("2 candidates selected")
│   ├── #srch-compare-trigger-btn ("⚖️ Compare Profiles")
│   └── #srch-eval-compare-trigger-btn ("📊 Evaluate Against Job")
│
└── #srch-comparison-eval-modal
    └── .srch-eval-modal-card
        ├── .srch-modal-header (Title, Subtitle, Close Button)
        ├── .srch-eval-context-bar (Target Job Badge, Cohort Chips, Timestamp)
        ├── .srch-cp-stat-grid (4 Top-Level Metric Summary Cards)
        │   ├── Candidates Count Card
        │   ├── Average Match Score Card
        │   ├── Eligible Count Card
        │   └── Review Required Card
        ├── #srch-eval-summary-banner (Deterministic Evaluation Summary)
        ├── .srch-match-tabs (Matrix, Insights, Candidates, Saved)
        ├── .srch-match-tab-content
        │   ├── #panel-eval-matrix (#srch-eval-matrix-table)
        │   ├── #panel-eval-insights (#srch-eval-insights-list)
        │   ├── #panel-eval-candidates (#srch-eval-candidates-grid)
        │   └── #panel-eval-saved (#srch-eval-saved-list)
        ├── .srch-match-disclaimer (Legal non-automated decision disclaimer)
        └── .srch-modal-footer (Save Snapshot, Export CSV, Close)
```

---

## 3. Accessibility & WAI-ARIA

- **Modal Semantics**: `role="dialog"`, `aria-modal="true"`, `aria-labelledby="srch-eval-modal-title"`.
- **Focus Management**: Focus is contained within the active modal; `Escape` key dismisses modal and restores focus.
- **Accessible Tabs**: Full tablist keyboard navigation (`role="tab"`, `aria-selected="true/false"`, `role="tabpanel"`).
- **Responsive Layout**: Wide tables feature horizontal scrolling (`overflow-x: auto`) and sticky headers to maintain readable alignment across all devices.

