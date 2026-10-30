# HirrApp Module 49 — Frontend Integration

## 1. UI Architecture & Stack

In adherence to HirrApp standards, the Fair Hiring user interface is built strictly with **HTML5, CSS3, and Vanilla JavaScript (ES Modules)** without third-party frameworks.

Implemented views:
1. **Application Details Drawer (`application-details.html`, `application-details.js`):**
   * **Active Blind Screening Banner (`#fair-hiring-banner`):** Displays a prominent indigo alert badge informing reviewers that blind screening is active, listing the current screening stage and explaining that candidate identifiers and unredacted resumes are masked to promote objective qualification review.
   * **Resume Masking Notice (`#ad-resume-restricted-badge`):** Disables direct resume download button during blind screening stages with tooltip explaining document restrictions.
   * **Reveal Candidate Identity Button (`#btn-reveal-identity`):** Visible only when candidate status matches permitted stages and required evaluations are satisfied.
   * **Identity Revealed Banner (`#fair-hiring-revealed-banner`):** Displays green confirmation banner upon unmasking, indicating who revealed the candidate, at what stage, and the associated justification.
   * **Reveal Candidate Modal (`#modal-reveal-candidate`):** Form prompting reviewer for mandatory justification reasoning before dispatching unmasking request to `/api/v1/recruiter/fair-hiring/applications/{id}/reveal`.
2. **Requisition Guardrail Settings (`jobs.html`, `jobs.js`):**
   * Added `🔒 Fair Hiring & Bias Controls` action in the requisition popover menu.
   * **Requisition Guardrails Modal (`#modal-fair-hiring-settings`):** Allows authorized recruiters to configure master toggle, masked recruitment stages (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`), masked candidate attributes, mandatory evaluation prerequisites, and permitted reveal stages.

---

## 2. Accessibility & Responsive Verification

* **Color Contrast:** Banner and badge tokens adhere to WCAG 2.1 AA standards (high-contrast text on soft indigo `#EEF2FF` / emerald `#DCFCE7` backgrounds).
* **Keyboard Accessibility:** Modal dialogs feature focus management and escape key handlers.
* **Responsive Layout:** Grid definitions adjust gracefully across desktop, tablet, and mobile breakpoints.
