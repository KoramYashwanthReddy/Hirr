# HirrApp Recruitment Architecture — Module 12
## Frontend Integration & UI Client Architecture Report

### 1. Frontend Integration Architecture
In accordance with HirrApp architecture constraints, all frontend integration uses the existing HTML, CSS, and Vanilla JavaScript design system without introducing third-party frontend frameworks.

---

### 2. Frontend Client Libraries Implemented & Enhanced

#### 2.1 Dedicated Candidate API Client
- **File**: [`src/main/resources/static/app/user/candidate-profile.api.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/candidate-profile.api.js)
- **Exported Operations**:
  - `getMyProfile()`: Calls `GET /api/v1/candidates/me/profile`.
  - `initializeProfile()`: Calls `POST /api/v1/candidates/me/profile/initialize`.
  - `updateProfile(data)`: Calls `PUT /api/v1/candidates/me/profile`.
  - `getCompleteness()`: Calls `GET /api/v1/candidates/me/completeness`.
  - `updateVisibility(mode)`: Calls `PUT /api/v1/candidates/me/visibility`.
  - `getPrivacySettings()`: Calls `GET /api/v1/candidates/me/privacy`.
  - `updatePrivacySettings(settings)`: Calls `PUT /api/v1/candidates/me/privacy`.
  - `getMyApplications()`: Calls `GET /api/v1/candidates/me/applications`.
  - `getMyApplicationById(id)`: Calls `GET /api/v1/candidates/me/applications/{id}`.
  - Sub-resource CRUD for Skills, Employment, Education, Certifications, and Projects.

#### 2.2 Recruiter Candidate Discovery Client Enhancement
- **File**: [`src/main/resources/static/app/recruiter/candidate-profile/candidate-profile.api.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/recruiter/candidate-profile/candidate-profile.api.js)
- **Enhancement**: Implemented automatic fallback to canonical `/api/v1/candidates/${id}/profile` if recruiter-scoped endpoint encounters network issues or standard REST format is requested.
- **Privacy Handlers**: Gracefully renders restricted-profile silhouettes when a candidate sets their profile to `PRIVATE`, suppressing sensitive data on the client side.

---

### 3. UI State Management & UX Guarantees
1. **Loading & Empty States**:
   - Initial profile load shows animated skeleton cards.
   - Missing profile triggers seamless invocation of `initializeProfile()` so the user is never stuck on a blank screen.
2. **Form Validation & Error States**:
   - Client-side validation mirrors backend rules (e.g. non-negative experience, date sequence).
   - Form controls show inline error messages upon `BadRequestException` (HTTP 400).
3. **Session Expiration & Unauthorized States**:
   - When token expires (HTTP 401), the client intercepts the failure and redirects to login with return URL preservation.
4. **No UI-Only Privacy Security**:
   - Sensitive fields (email, phone, private resumes) are omitted from the HTTP response payload by the backend, ensuring client-side DOM inspection cannot reveal hidden private data.

