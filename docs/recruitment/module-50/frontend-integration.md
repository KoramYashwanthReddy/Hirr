# Frontend Integration — Career Passport & Application Modal

## 1. Candidate Portal Integration
The Career Passport workspace is integrated as an accessible, responsive dashboard under the candidate portal.

### 1.1 File Architecture
- `src/main/resources/static/app/user/passport/`:
  - `passport.html`: Semantic HTML structure featuring completeness gauge, professional snapshot, resume library, saved cover letter cards, and reusable answer widgets.
  - `passport.css`: Clean, mobile-friendly styles adhering to HirrApp design guidelines.
  - `passport.js`: Vanilla JavaScript DOM controller orchestrating CRUD actions, modal management, and JSON export downloads.
  - `passport.api.js`: API client module providing standard async methods for backend communication.

---

## 2. Dynamic Prefill in Job Application Modal
When a candidate navigates to any job opening (`job-detail.html`) and clicks **"Apply Now"**:
1. The modal triggers `GET /api/v1/candidates/kit/prefill?jobId={jobId}` via `passportApi.getPrefillKit(jobId)`.
2. The modal pre-populates:
   - Primary Resume selection (with option to switch).
   - Default Cover Letter content into an editable textarea.
   - Profile contact details and saved reusable answers into form fields.
3. If any mandatory form field remains empty, the missing fields badge renders above the submit button.
4. The explicit consent disclosure box is presented to the candidate with mandatory acknowledgment.
5. On clicking **"Submit Application"**, the snapshot payload (including `coverLetterContent` and `answers`) is sent to `POST /api/v1/jobs/{jobId}/applications`.

---

## 3. Accessibility & Responsive Design
- Form controls use explicit `<label for="...">` bindings and `aria-*` tags.
- Modals trap focus and allow `Esc` key dismissal.
- Full responsive support down to 320px mobile viewport widths.

