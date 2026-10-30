# Security & Tenant Isolation Report — Module 50

## 1. Security Architecture
Module 50 implements defense-in-depth across authentication, authorization, multi-tenant isolation, and data privacy.

---

## 2. Access Controls & RBAC
- All endpoints in `CareerPassportController` are guarded with `@PreAuthorize("isAuthenticated()")`.
- The current authenticated user identity is injected securely via Spring Security's `@AuthenticationPrincipal UserPrincipal principal`.
- The backend never trusts client-submitted `userId` parameters in URL paths or request bodies for identity resolution.

---

## 3. Defense Against IDOR (Insecure Direct Object References)
- When querying, modifying, or deleting resources (e.g. cover letters or reusable answers):
  ```java
  CandidateCoverLetter letter = coverLetterRepository.findByIdAndUserId(id, principal.getId())
          .orElseThrow(() -> new ResourceNotFoundException("Cover letter not found with id: " + id));
  ```
- If User A attempts to access or mutate User B's cover letter or answer by guessing an integer ID, the query returns empty and the service throws `ResourceNotFoundException`.
- Automated security test `testCandidateIsolationAndCrossCandidateSecurity` verifies this IDOR protection explicitly.

---

## 4. Multi-Tenant Protection
- Candidate Career Passport data is strictly decoupled from employer tenant domains (`company_id`).
- Recruiters belonging to Company X have zero visibility into a candidate's Career Passport workspace or saved draft letters.
- Only when an application is explicitly submitted does Company X receive a read-only historical application snapshot.
- Company X cannot view applications submitted by the candidate to Company Y.

---

## 5. Input Sanitation & Validation
- Jakarta Validation (`@Valid`, `@NotBlank`, `@Size`) is enforced on all incoming request bodies (`CreateCoverLetterRequest`, `SaveReusableAnswerRequest`).
- Question keys are normalized to alphanumeric and lowercase representations (`work_authorization`).
- HTML escaping is applied to all string interpolations in the frontend to neutralize Cross-Site Scripting (XSS).

