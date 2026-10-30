# Frontend Integration — Candidate Transparency UI

## 1. User Interface Experience
In response to user feedback on the minimal modal view, Module 48 replaces the cramped dialog with a state-of-the-art **Slide-Over Transparency Drawer** on `applications.html` while also synchronizing the dedicated full page `application-detail.html`.

### Key UX Components:
1. **Interactive Slide-Over Drawer (`#usr-app-drawer-panel`)**:
   - Slides smoothly from the right side of the screen with a frosted backdrop blur.
   - Preserves candidate context on the applications table while providing full transparency.
   - Deep-linkable via query parameter: `/app/user/applications/applications.html?id=361`.
2. **Transparent Status Banner (`.usr-transparency-banner`)**:
   - Dynamic color gradient based on application status (blue for active/screening, purple for interview, green for offer/hired, red for rejected).
   - Displays clear human status title, explanation text, and "Next Step" pill.
3. **Employer Response Commitment Box (`.usr-commitment-card`)**:
   - Highlights the deadline established by the employer with commitment category.
   - Shows recruiter's explanation.
   - Displays an objective warning banner if the target date has passed (`isOverdue == true`):
     *"The expected response date has passed. The hiring team has been automatically flagged. Your application status remains actively recorded."*
4. **Progression Journey Stepper (`.usr-stepper-track`)**:
   - 5-stage visual progress trail (`1. Applied`, `2. Screening`, `3. Interview`, `4. Offer`, `5. Hired`) with completion checkmarks.
5. **Milestone Timeline (`.usr-timeline-container`)**:
   - Chronological vertical timeline detailing application events.
6. **Questionnaire Q&A Cards (`.usr-qa-list`)**:
   - Formatted using `HUMAN_FIELD_LABELS` (e.g. `work_authorization` renders as *"Are you legally authorized to work in this location?"* with clean boolean badges).
7. **Document & Resume Attachments (`.usr-doc-banner`)**:
   - Verified resume card with one-click download action.
8. **Withdraw Action (`#drw-withdraw-btn`)**:
   - Prominent red action button for non-terminal applications with confirmation modal and cancellation handling.

## 2. Shared Architecture
Both `applications.js` and `application-detail.js` leverage the unified `applications.api.js` client and share identical design tokens, CSS variables, and human label mappings.

