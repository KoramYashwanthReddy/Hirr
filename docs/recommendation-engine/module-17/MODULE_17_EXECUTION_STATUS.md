# MODULE 17: PERSONALIZED CANDIDATE DISCOVERY & RECOMMENDATION ENGINE
## Execution Status & Sign-off

**Status**: **COMPLETE & VERIFIED (100%)**  
**Date**: October 17, 2026  
**Module**: Module 17 — Personalized Candidate Discovery & Recommendation Engine  
**Owning Phase**: Phase 4 — Recruiter Talent Discovery & Requisition Matching  
**Next Module**: **Module 18 — Similar Candidate & Talent Pool Recommendations**  

---

### Implementation Checklist

- [x] Authoritative roadmap inspected and Module 17 confirmed as **Personalized Candidate Discovery & Recommendation Engine** in Phase 4.
- [x] Verified completion status of Modules 01–16 (280 Java tests and 172 JS tests passing).
- [x] Reused canonical `User`, `UserProfile`, `UserSkill`, `UserExperience`, `UserEducation`, `JobPosting`, `Company`, `CompanyMember`, and `RecommendationFeedback` models without schema duplication.
- [x] Reused Module 16's canonical candidate-to-job compatibility engine as the foundation for candidate discovery without creating a duplicate scoring formula.
- [x] Role & authorization rules strictly enforced:
  - Caller must possess authorized talent acquisition role (`Role.RECRUITER`, `Role.HIRING_MANAGER`, `Role.COMPANY_ADMIN`, `Role.COMPANY_OWNER`).
  - Caller must be an active member of the company managing the requisition (`securityValidator.assertCompanyRecruiterAccess(principal, companyId)`).
  - Multi-tenant boundary enforced on every request without trusting client-supplied identifiers.
- [x] Candidate eligibility and privacy controls implemented:
  - Account must be active (`isActive() == true`).
  - Account must be regular candidate (`Role.USER`).
  - Administrative accounts (`Role.ADMIN`, `Role.SUPER_ADMIN`) strictly excluded from candidate discovery pools.
  - Candidate profile visibility controls enforced (`publicVisibility == true`).
  - Suppressed and dismissed candidates excluded (`findActiveSuppressedTargetIds`).
- [x] Candidate dismissal & suppression integration:
  - `POST /api/v1/recommendations/candidates/{candidateId}/dismiss`
  - `DELETE /api/v1/recommendations/candidates/{candidateId}/dismiss`
  - Integrated with canonical `recommendation_feedback` table (`category = CANDIDATES`, `feedbackType = DISMISS`).
  - Immediate cache invalidation on dismissal and undo dismissal.
- [x] Multi-factor candidate filtering implemented:
  - Job requisition ID (`jobId`)
  - Required & preferred skills (`skills`)
  - Experience tenure range (`minExperience`, `maxExperience`)
  - Location matching (`location`)
  - Work arrangement mode (`workMode`: Remote, Hybrid, Onsite)
  - Minimum compatibility score (`minScore`)
  - Compatibility tier (`compatibilityLevel`)
  - Application status (`hasApplied`: applied vs discovered)
  - Free text keyword query (`query`)
- [x] Deterministic ranking & stable sorting:
  - Supported criteria: `COMPATIBILITY`, `EXPERIENCE`, `RECENT`, `NAME`.
  - Direction: `ASC`, `DESC`.
  - Secondary tie-breaker: `candidateId ASC`.
  - Bounded pagination: 1–50 items per page.
- [x] Redis caching & tenant isolation:
  - Key format: `hirr:rec:cand:disc:c:{companyId}:r:{recruiterId}:j:{jobId}:p{page}:s{size}:{hash}`
  - TTL: 60 minutes.
  - Invalidation: `CacheInvalidationService.invalidateCandidateDiscovery(companyId)`.
- [x] REST API endpoints exposed via `CandidateDiscoveryController`:
  - `GET /api/v1/recommendations/candidates` (Candidate discovery feed with multi-factor filters)
  - `GET /api/v1/recommendations/candidates/context` (Recruiter active company and requisition selector metadata)
  - `GET /api/v1/recommendations/candidates/{candidateId}` (In-depth candidate compatibility breakdown)
  - `POST /api/v1/recommendations/candidates/{candidateId}/dismiss` (Dismiss candidate recommendation)
  - `DELETE /api/v1/recommendations/candidates/{candidateId}/dismiss` (Revert candidate dismissal)
- [x] Recruiter Workspace UI integration:
  - `src/main/resources/static/app/recruiter/candidates/candidates.html`: Upgraded with title **Recommended Candidates**, company badge, requisition selector, rich filter toolbar, match pills, skill chips, tenure summary, application badges, and dismiss actions.
  - `src/main/resources/static/app/recruiter/candidates/candidates.css`: Complete styling for score badges, skill chips, state messages, and toast notifications.
  - `src/main/resources/static/app/recruiter/candidates/candidates.api.js`: Clean client connecting to `/api/v1/recommendations/candidates` endpoints with zero fake data.
  - `src/main/resources/static/app/recruiter/candidates/candidates.js`: Live data rendering, debounced filtering, dynamic requisition switching, and dismissal with interactive Undo toast.
- [x] Automated test suites executed and verified:
  - Java Unit tests: `CandidateDiscoveryServiceTest.java` (9/9 passing).
  - Java MockMvc tests: `CandidateDiscoveryControllerTest.java` (5/5 passing).
  - Java Module 16 regression tests: `CandidateJobMatchingServiceTest.java` (5/5 passing), `CandidateJobMatchingControllerTest.java` (4/4 passing).
  - Full Recommendation Java test suite: 280/280 passing with 0 failures, 0 errors.
  - Frontend JavaScript test suite: `candidate-discovery.test.mjs` (7/7 passing).
  - Full Frontend JavaScript test suite: 172/172 passing with 0 failures.
