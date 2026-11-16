# duplicate frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L40 — @PostMapping({"/api/v1/candidates/{candidateId}/duplicate-checks", "/api/candidates/{candidateId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L58 — @GetMapping({"/api/v1/candidates/{candidateId}/duplicate-checks", "/api/candidates/{candidateId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L82 — @PostMapping({"/api/v1/applications/duplicate-checks", "/api/applications/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L98 — @PostMapping({"/api/v1/resumes/{resumeId}/duplicate-checks", "/api/resumes/{resumeId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L120 — @GetMapping({"/api/v1/duplicate-findings/{findingId}", "/api/duplicate-findings/{findingId}"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L136 — @GetMapping({"/api/v1/companies/{companyId}/duplicate-detections", "/api/companies/{companyId}/duplicate-detections"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L159 — @PostMapping({"/api/v1/referrals/{referralId}/duplicate-checks", "/api/referrals/{referralId}/duplicate-checks"})
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L171 — @GetMapping({"/api/v1/referrals/{referralId}/duplicate-checks", "/api/referrals/{referralId}/duplicate-checks"})

Frontend candidates:

- frontend\app\admin\duplicate-reconciliation\duplicate-reconciliation.api.js
- frontend\app\admin\duplicate-reconciliation\duplicate-reconciliation.css
- frontend\app\admin\duplicate-reconciliation\duplicate-reconciliation.html
- frontend\app\admin\duplicate-reconciliation\duplicate-reconciliation.js
- frontend\app\admin\referral\duplicates.api.js
- frontend\app\admin\referral\duplicates.css
- frontend\app\admin\referral\duplicates.html
- frontend\app\admin\referral\duplicates.js
- frontend\tests\duplicate-reconciliation.test.mjs
- frontend\tests\referral-duplicates.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as duplicate controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
