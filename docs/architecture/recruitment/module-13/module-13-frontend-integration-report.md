# HirrApp Module 13 — Frontend Integration & User Experience Report

## 1. Overview & Architectural Boundaries

Module 13 integrates the application submission, duplicate prevention, and reapplication policy engine into HirrApp's native frontend. In strict adherence to project governance rules:
- No external frontend frameworks (e.g. React, Vue, Angular) were introduced.
- Existing HTML5, CSS3, and Vanilla ES6 JavaScript modules were enhanced cleanly.
- Pre-flight eligibility inspection ensures that candidates receive immediate, visual guidance before investing time in lengthy application forms.

---

## 2. Key Frontend Components Enhanced

### 2.1 `job-detail.api.js` (API Gateway Adapter)
Added `checkEligibility(jobId)` method providing dual-path fallback resolution:
```javascript
async checkEligibility(jobId) {
    try {
        const token = storage.getToken();
        const response = await fetch(`/api/v1/applications/jobs/${jobId}/eligibility`, {
            headers: {
                'Authorization': `Bearer ${token}`,
                'Content-Type': 'application/json'
            }
        });
        if (!response.ok) {
            const fb = await fetch(`/api/jobs/${jobId}/eligibility`, {
                headers: { 'Authorization': `Bearer ${token}`, 'Content-Type': 'application/json' }
            });
            if (!fb.ok) return null;
            const fbRes = await fb.json();
            return fbRes.data || fbRes;
        }
        const res = await response.json();
        return res.data || res;
    } catch (err) {
        console.warn('[JobDetailAPI] Error checking application eligibility:', err);
        return null;
    }
}
```

### 2.2 `apply-job-modal.js` (Interactive Application Modal)
Enhanced `openApplyJobModal(job, onSuccess)` to perform parallel pre-flight validation:
1. Concurrently fetches eligibility status, candidate resumes, and the job screening form.
2. If `eligibility.eligible == false`, halts modal form rendering and renders `renderIneligible(eligibility)`.

#### Dedicated Ineligible States
- **State A: Active Application Present**:
  - Displays icon `📋` and title *"Active Application Found"*.
  - Message: *"You currently have an active application for this job (Status: SCREENING)."*
  - CTA button: `[View My Applications]` navigating to `/app/user/applications/applications.html`.
- **State B: 90-Day Cooldown Active (`REC-001`)**:
  - Displays icon `⏳` and title *"Reapplication Cooldown Active"*.
  - Message: *"Per recruitment policy (REC-001), a 90-day cooldown applies after a rejection. You will be eligible to reapply on **2026-12-13** (45 days remaining)."*
  - CTA button: `[View My Applications]` and `[Close]`.
- **State C: Position Closed or Inactive**:
  - Displays notice explaining position is not accepting applications.

### 2.3 Error Handling & Server-Side Conflict Rendering
When submitting:
- If a concurrent duplicate occurs or policy violation returns HTTP 409 Conflict:
  - Error message from backend is rendered in `#ajm-error-box` with smooth scroll into view.
  - Submit button re-enables to allow user correction.
  - No raw stack traces or JSON blobs are exposed to the user.

---

## 3. User Experience Workflow Comparison

```mermaid
flowchart TD
    A["Candidate visits Job Detail Page"] --> B["Clicks '1-Click Apply' or 'Apply Now'"]
    B --> C["openApplyJobModal() executes"]
    C --> D{"jobDetailApi.checkEligibility()"}
    
    D -->|"hasActiveApplication == true"| E["Display 'Active Application Found' Dialog<br>Link: View My Applications"]
    D -->|"cooldownActive == true"| F["Display '90-Day Cooldown' Dialog<br>Remaining Days & Eligible Date Shown"]
    D -->|"eligible == true"| G["Render Screening Questions & Resume Selector"]
    
    G --> H["Candidate clicks 'Submit Application'"]
    H --> I{"Backend Validation & Concurrency Lock"}
    
    I -->|"201 Created"| J["Render Application Successful Confirmation<br>Update CTA Button to 'Applied'"]
    I -->|"409 Conflict"| K["Render In-dialog Error Banner with Conflict Rationale"]
```

---

## 4. Accessibility & Responsive Verification

- **Keyboard Navigation**: Ineligible dialogs support `Escape` key and standard focus trapping on primary action buttons.
- **Screen Reader Compatibility**: Headers and alert banners use semantic `h3`, `p`, and `role="alert"` attributes.
- **Mobile Responsive**: Modal cards adapt down to 320px viewport widths with responsive padding, stacked buttons, and touch-friendly hit targets (min 44px height).

