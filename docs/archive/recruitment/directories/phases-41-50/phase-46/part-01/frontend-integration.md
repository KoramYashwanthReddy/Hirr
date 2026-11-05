# Frontend Integration — Trust Badges & Fraud Reporting

## 1. Candidate Job Detail Page

File: `src/main/resources/static/app/user/job-detail/job-detail.js`

### 1.1 Header Verified Badge Rendering
When a job contains `employerVerified = true` or `isCompanyVerified = true`:
- Displays blue SVG shield checkmark beside the company name.
- Renders `jd-header-network-tag` with `"Verified Job Posting"`.
- Adds verified badge to `.jd-badges-pills-row`:
  ```html
  <span class="jd-badge-pill jd-badge-verified">
      <svg width="14" height="14" fill="#0A66C2">...</svg>
      Verified Employer
  </span>
  ```

### 1.2 Authenticity Confirmed Badge
When `jobAuthenticityStatus = "VERIFIED"`, displays:
```html
<span class="jd-badge-pill jd-badge-authenticity">
    <svg width="14" height="14" fill="#059669">...</svg>
    Authenticity Confirmed
</span>
```

---

## 2. Report Suspicious Job Modal

File: `src/main/resources/static/app/user/job-detail/report-job-modal/report-job-modal.js`

### 2.1 Invocation Trigger
Available on any job posting:
```javascript
openReportJobModal(jobId, jobTitle, companyName);
```

### 2.2 Category Selection Wizard
1. **Main Categories**:
   - Suspicious or Fraudulent Activity
   - Inappropriate or Discriminatory Content
   - Broken Links or Incorrect Information
   - Intellectual Property Infringement
2. **Sub-Category Questionnaire**: Detailed checkboxes and radio buttons.
3. **Submission**:
   Calls `POST /api/v1/jobs/{jobId}/reports` with mapped category (`SUSPECTED_FRAUD`, `FEE_OR_PAYMENT_REQUEST`, etc.).
4. **Success View**: Displays reference code confirmation (`report-success-view.js`).

