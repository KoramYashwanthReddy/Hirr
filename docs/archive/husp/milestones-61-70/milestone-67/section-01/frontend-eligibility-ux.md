# HUSP Module 67 — Frontend Eligibility UX & Accessible Dialog

## 1. Overview and Design Principles

The frontend implementation of HUSP Module 67 provides recruiters with instantaneous, transparent insight into why a candidate is eligible or ineligible for a specific requisition.
Consistent with HirrApp enterprise principles:
* **Zero build tool requirement**: Pure vanilla HTML5, semantic CSS3, and modern modular ES6+ JavaScript.
* **LinkedIn-Style Aesthetics**: Clean, card-based enterprise UI with balanced whitespace, subtle borders, high-contrast badges, and accessible typography.
* **Strict Non-Destructive Extension**: Does not replace or break existing search cards, pagination, facets, or Boolean/NLP search controls.

---

## 2. Component Structure

### 2.1 Candidate Card Trigger Button
On every candidate result card in the "People & Candidates" section, an action button is rendered:
```html
<button type="button" class="srch-el-trigger-btn" data-candidate-id="123" data-candidate-name="John Doe" aria-label="Check Eligibility for John Doe">
  🎯 Eligibility
</button>
```

### 2.2 Modal Dialog (`#srch-eligibility-modal`)
The modal adheres to WAI-ARIA standards for accessibility:
* Attributes: `role="dialog"`, `aria-modal="true"`, `aria-labelledby="srch-el-title"`.
* Keyboard controls: `Escape` key dismisses modal; `Tab` key is trapped within modal bounds.
* Backdrop dismissal: Clicking the dimmed backdrop closes the modal safely without state mutation.

```html
<div id="srch-eligibility-modal" class="srch-el-modal-backdrop" aria-hidden="true" role="dialog" aria-modal="true">
  <div class="srch-el-modal-card">
    <!-- Header -->
    <div class="srch-el-header">
      <div class="srch-el-header-left">
        <h3 id="srch-el-title">🎯 Candidate Eligibility Evaluation</h3>
        <p id="srch-el-subtitle">Evaluating candidate against active job requisition criteria</p>
      </div>
      <button type="button" id="srch-el-close-btn" class="srch-el-close" aria-label="Close modal">&times;</button>
    </div>

    <!-- Job Selection Target -->
    <div class="srch-el-target-banner">
      <span class="srch-el-target-label">Target Role:</span>
      <strong id="srch-el-job-title">Senior Full Stack Engineer (Req-001)</strong>
    </div>

    <!-- Status Banner -->
    <div id="srch-el-status-box" class="srch-el-status-box srch-el-status-ELIGIBLE">
      <div class="srch-el-status-badge">ELIGIBLE</div>
      <div class="srch-el-status-summary" id="srch-el-status-summary">Candidate satisfies all mandatory job criteria.</div>
    </div>

    <!-- 4-Card Metrics Grid -->
    <div class="srch-el-metrics-grid">
      <!-- Experience Card -->
      <div class="srch-el-card">
        <div class="srch-el-card-title">Experience</div>
        <div class="srch-el-card-val" id="srch-el-exp-val">5.5 yrs</div>
        <div class="srch-el-card-sub" id="srch-el-exp-sub">Req: >= 3.0 yrs (Relevant: 4.2 yrs)</div>
      </div>
      <!-- Education Card -->
      <div class="srch-el-card">
        <div class="srch-el-card-title">Education</div>
        <div class="srch-el-card-val" id="srch-el-edu-val">BACHELORS</div>
        <div class="srch-el-card-sub" id="srch-el-edu-sub">Field: Computer Science (Match)</div>
      </div>
      <!-- Certifications Card -->
      <div class="srch-el-card">
        <div class="srch-el-card-title">Certifications</div>
        <div class="srch-el-card-val" id="srch-el-cert-val">2 / 2</div>
        <div class="srch-el-card-sub" id="srch-el-cert-sub">Active & Verified</div>
      </div>
      <!-- Employment Match Card -->
      <div class="srch-el-card">
        <div class="srch-el-card-title">Role & Mode</div>
        <div class="srch-el-card-val" id="srch-el-work-val">MATCH</div>
        <div class="srch-el-card-sub" id="srch-el-work-sub">Full-Time / Hybrid</div>
      </div>
    </div>

    <!-- Warnings / Missing Information -->
    <div id="srch-el-warning-box" class="srch-el-warning-box" style="display:none;"></div>

    <!-- Granular Audit Evidence Trail -->
    <div class="srch-el-trail-section">
      <h4>Evaluation Evidence & Verification Trail</h4>
      <div id="srch-el-trail-list" class="srch-el-trail-list"></div>
    </div>
  </div>
</div>
```

---

## 3. Visual States & Status Styling

Status containers use semantic, high-contrast color codings:
* `ELIGIBLE`: Green (#107c41 background, #0b5a2e border, #ffffff text badge).
* `POTENTIALLY_ELIGIBLE`: Amber (#995b00 background, #704300 border).
* `INELIGIBLE`: Red (#c42b1c background, #8e1f14 border).
* `INSUFFICIENT_INFORMATION`: Blue/Purple (#005a9e background).
* `NOT_EVALUATED`: Neutral gray (#605e5c background).

---

## 4. Lifecycle & API Integration

1. User clicks `🎯 Eligibility` on candidate card.
2. `search.js` extracts `data-candidate-id` and retrieves the candidate name.
3. If no active job requisition is pre-selected, the modal defaults to the first available open requisition in user session.
4. `search.api.js` fires `evaluateCandidateEligibility({ jobId, candidateId })`.
5. Upon arrival of JSON response, the modal populates:
   - Summary status badge
   - Total & relevant experience cards
   - Education qualification card
   - Certification active check
   - Unmet mandatory vs preferred criteria breakdown
   - Traceable evidence list
6. Focus is transferred to the modal dialog for screen reader accessibility.

