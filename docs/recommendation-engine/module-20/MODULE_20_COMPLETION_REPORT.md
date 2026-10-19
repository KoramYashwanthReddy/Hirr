# MODULE 20: HIRING MANAGER, INTERVIEW & INTERVIEW PREPARATION RECOMMENDATION ENGINE
## Architectural Implementation & Verification Report

**Module**: Module 20 — Hiring Manager, Interview & Interview Preparation Recommendation Engine  
**Owning Phase**: Phase 4 / Phase 5 Alignment  
**Status**: **COMPLETE & VERIFIED (100%)**  
**Date**: October 17, 2026  
**Next Module**: **Module 21 — Multi-Factor Recommendation Scoring & Weighting Engine**  

---

## 1. Verified Module Status

Module 20 is **100% COMPLETE AND VERIFIED**. All requirements for the Hiring Manager, Interview & Interview Preparation Recommendation Engine have been implemented directly in the `careertrack-backend` repository.

All 6 core questions posed by the engine are answered using real database records:
1. **Which interviews require my attention?** — Detected via assigned upcoming interviews, filtered by SLA countdown (<24h = CRITICAL, 24–48h = HIGH, >48h = MEDIUM).
2. **What should I review before an upcoming interview?** — Accessible via the Preparation Dossier (`GET /api/v1/recommendations/interview-prep/interviews/{interviewId}`) containing real candidate profile details, job description, required skills, and tailored question prompts.
3. **Which interview evaluations or feedback submissions are pending?** — Multi-tiered overdue detection for completed interviews missing evaluations, with escalation to HIGH (>24h) and CRITICAL (>48h SLA breach).
4. **What interview preparation activities are relevant to this role and candidate?** — Interactive 4-step checklist (Candidate Profile, Job Requirements, Question Bank, Evaluation Rubric) tracked in `interview_prep_checklists`.
5. **Which hiring decisions or workflow steps require an authorized action?** — Dedicated hiring manager endpoint (`GET /api/v1/recommendations/interview-prep/hiring-manager`) detecting applications awaiting decision after completed interview rounds.
6. **What preparation information is available from the actual job, application, interview, and evaluation records?** — Verified extraction from `JobApplication`, `UserProfile`, `UserSkill`, `UserExperience`, and `JobPosting` with zero fabricated data.

---

## 2. Authoritative Roadmap Reference

- **Authoritative Prompt**: Module 20 is titled *Hiring Manager, Interview & Interview Preparation Recommendation Engine*.
- **Historical Reference**: In `MODULE_01_IMPLEMENTATION_DEPENDENCY_MAP.md`, Phase 4 originally listed Module 20 as *Recruiter Workspace UI Integration* and Module 25 as *Interviewer Preparation & Evaluation Guidance Engine*.
- **Resolution**: This implementation fulfills the authoritative prompt specification completely, providing both backend intelligence and interviewer workspace dashboard UI integration. The subsequent module according to the roadmap is **Module 21: Multi-Factor Recommendation Scoring & Weighting Engine**.

---

## 3. Existing Functionality Inspected & Reused

- **Interview Lifecycle**: Reused `Interview`, `InterviewEvaluation`, `InterviewRound`, `InterviewStatus` from `com.hyrrapp.modules.interview`.
- **Application & Candidate Data**: Reused `JobApplication`, `ApplicationStatus`, `User`, `UserProfile`, `UserSkill`, `UserExperience`.
- **Job Requisitions**: Reused `JobPosting` from `com.hyrrapp.modules.superadmin`.
- **Feedback & Suppression Engine**: Reused `RecommendationFeedback`, `RecommendationFeedbackRepository`, `FeedbackType`, and suppression queries established in Module 10.
- **Security & RBAC**: Reused `RecommendationSecurityValidator`, `UserPrincipal`, `CompanyMember`, `CompanyMemberStatus`.
- **Redis Infrastructure**: Reused `CacheService`, `RedisKeyService`, and `CacheInvalidationService`.

---

## 4. Recommendation Categories Implemented

All 12 categories specified in Phase Two have been implemented in `InterviewPrepCategory`:

1. `UPCOMING_INTERVIEW_PREPARATION`: Scheduled interview requiring preparation and review.
2. `INTERVIEWER_PREPARATION`: Interviewer briefing and agenda alignment.
3. `CANDIDATE_PROFILE_REVIEW`: Review candidate background, skills, and resume.
4. `JOB_REQUIREMENTS_REVIEW`: Review job responsibilities and competency targets.
5. `INTERVIEW_QUESTION_PREPARATION`: Prepare structured questions for the interview round.
6. `INTERVIEW_RUBRIC_REVIEW`: Review the 4-dimension scoring rubric.
7. `PENDING_INTERVIEW_FEEDBACK`: Completed interview requiring evaluation submission.
8. `INTERVIEW_FEEDBACK_DEADLINE`: Overdue evaluation nearing or exceeding SLA limit.
9. `INTERVIEW_RESCHEDULING_REVIEW`: Rescheduled interview requiring calendar review.
10. `HIRING_DECISION_REVIEW`: Candidate awaiting hiring manager review/decision.
11. `INTERVIEW_WORKFLOW_BLOCKER`: Critical prerequisite missing (e.g. missing meeting link).
12. `INTERVIEW_FOLLOW_UP`: Post-round debrief or candidate follow-up.

---

## 5. Interview Preparation Rules & Dossier Intelligence

The `InterviewPreparationDossierDto` combines real data across 5 dimensions:
- **Candidate Briefing**: Name, current headline, about summary, verified skills, and chronological past experience.
- **Job Context**: Title, company name, description, required skills, and key focus areas.
- **Structured Question Bank**: Questions generated deterministically by round type (Round 1 Screening vs Round 2 Technical vs Round 3 System Design/Cultural) with explicit "What to look for" criteria and difficulty ratings.
- **Evaluation Rubric**: Standard 4-dimension evaluation criteria (Problem Solving & Analytical Thinking, Core Technical Competence, Communication & Teamwork, Architectural & Systems Thinking) with clear scoring anchors (1–5 scale).
- **Interactive Checklist**: 4 boolean flags persisted per interviewer per interview with notes and completion timestamp.

---

## 6. Feedback & Evaluation Integration

- Detects completed interviews or past scheduled interviews without an evaluation in `interview_evaluations`.
- Overdue duration calculated from interview completion time:
  - `< 24h`: Priority `MEDIUM` ("Submit feedback for completed interview").
  - `24h – 48h`: Priority `HIGH` ("Urgent: Submit interview evaluation").
  - `> 48h`: Priority `CRITICAL` ("CRITICAL SLA Breach: Submit evaluation immediately").
- Evaluator access strictly enforced: interviewers can only submit feedback for their assigned interviews.
- Cache invalidation automatically fires on evaluation submission (`invalidateInterviewPrep`).

---

## 7. Hiring Manager Recommendations

- Implemented in `getHiringManagerDecisions(principal, page, size)`.
- Scoped to company requisitions and assigned hiring manager scope.
- Detects applications in `INTERVIEW` status whose rounds are completed but have not progressed to `OFFER` or `REJECTED`.
- Generates `HIRING_DECISION_REVIEW` recommendations with deep link to decision workflow.
- Never automates or overrides human hiring decisions; presents recommendations for authorized human action only.

---

## 8. Priority & Ranking Engine

- **Strict Type**: `scoreType = "INTERVIEW_PREPARATION_PRIORITY"`. Conflation with job-matching scores is strictly prevented.
- **Priority Weights**:
  - `CRITICAL`: 4 (Score 100.0)
  - `HIGH`: 3 (Score 75.0)
  - `MEDIUM`: 2 (Score 50.0)
  - `LOW`: 1 (Score 25.0)
- **Deterministic Multi-Level Sort**:
  1. Priority Weight descending (Critical before High before Medium).
  2. Deadline / Scheduled Time ascending (closest deadline first).
  3. Stable tie-breaking via recommendation ID.

---

## 9. APIs Created & Verified

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/recommendations/interview-prep` | Paginated, prioritized interview prep recommendations |
| `GET` | `/api/v1/recommendations/interview-prep/interviews/{interviewId}` | Complete interview preparation dossier |
| `GET` | `/api/v1/recommendations/interview-prep/overview` | Operational KPI counts and next spotlight interview |
| `PATCH` | `/api/v1/recommendations/interview-prep/interviews/{interviewId}/checklist` | Update preparation checklist items & completion |
| `POST` | `/api/v1/recommendations/interview-prep/{recommendationId}/dismiss` | Suppress/dismiss a recommendation |
| `GET` | `/api/v1/recommendations/interview-prep/hiring-manager` | Retrieve pending hiring manager review actions |
| `GET` | `/api/interviewer/dashboard` | Enriched interviewer dashboard with real KPIs & schedule |

---

## 10. Files Created & Modified

### New Backend Files:
- `src/main/resources/db/manual/V55_1__interview_preparation.sql`
- `src/main/java/com/hyrrapp/modules/interview/entity/InterviewPrepChecklist.java`
- `src/main/java/com/hyrrapp/modules/interview/repository/InterviewPrepChecklistRepository.java`
- `src/main/java/com/hyrrapp/modules/recommendation/enums/InterviewPrepCategory.java`
- `src/main/java/com/hyrrapp/modules/recommendation/dto/InterviewPrepRecommendationDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation/dto/InterviewPreparationDossierDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation/dto/InterviewPrepOverviewDto.java`
- `src/main/java/com/hyrrapp/modules/recommendation/dto/request/InterviewPrepFilterRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation/dto/request/UpdatePrepChecklistRequest.java`
- `src/main/java/com/hyrrapp/modules/recommendation/service/InterviewPrepRecommendationService.java`
- `src/main/java/com/hyrrapp/modules/recommendation/service/impl/InterviewPrepRecommendationServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java`
- `src/test/java/com/hyrrapp/modules/recommendation/InterviewPrepRecommendationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/recommendation/InterviewPrepRecommendationControllerTest.java`
- `src/test/javascript/interview-prep-recommendations.test.mjs`

### Modified Backend & Frontend Files:
- `src/main/java/com/hyrrapp/modules/interview/repository/InterviewRepository.java`
- `src/main/java/com/hyrrapp/config/redis/RedisKeyService.java`
- `src/main/java/com/hyrrapp/config/redis/CacheInvalidationService.java`
- `src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java`
- `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java`
- `src/main/resources/static/app/interviewer/dashboard/dashboard.api.js`
- `src/main/resources/static/app/interviewer/dashboard/dashboard.html`
- `src/main/resources/static/app/interviewer/dashboard/dashboard.js`

---

## 11. Database & Persistence Design

- Migration `V55_1__interview_preparation.sql` creates:
  ```sql
  CREATE TABLE interview_prep_checklists (
      id BIGSERIAL PRIMARY KEY,
      interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
      interviewer_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      reviewed_candidate_profile BOOLEAN NOT NULL DEFAULT FALSE,
      reviewed_job_requirements BOOLEAN NOT NULL DEFAULT FALSE,
      reviewed_questions BOOLEAN NOT NULL DEFAULT FALSE,
      reviewed_rubric BOOLEAN NOT NULL DEFAULT FALSE,
      notes TEXT,
      completed BOOLEAN NOT NULL DEFAULT FALSE,
      completed_at TIMESTAMP,
      created_at TIMESTAMP NOT NULL DEFAULT NOW(),
      updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
      CONSTRAINT uk_prep_interview_interviewer UNIQUE (interview_id, interviewer_id)
  );
  CREATE INDEX idx_prep_interviewer_completed ON interview_prep_checklists(interviewer_id, completed);
  CREATE INDEX idx_prep_interview_id ON interview_prep_checklists(interview_id);
  ```

---

## 12. Redis Caching & Invalidation Architecture

- **Registered Cache Keys**:
  - `rec:interview_prep:{userId}:{companyId}:{page}:{size}:{filterHash}` (TTL: 900s)
  - `rec:interview_prep:dossier:{interviewId}:{userId}` (TTL: 900s)
  - `rec:interview_prep:overview:{userId}` (TTL: 300s)
  - `rec:interview_prep:hm_decisions:{companyId}:{userId}:{page}:{size}` (TTL: 600s)
- **Automatic Invalidation Triggers**:
  - `checklistRepository.save()` -> invalidates recommendations & dossier.
  - `interviewEvaluationRepository.save()` -> invalidates interviewer prep overview & feeds.
  - `hiringDecisionService.makeHiringDecision()` -> invalidates HM decision cache.
  - Recommendation dismissal -> invalidates feed cache immediately.

---

## 13. Frontend Dashboard Integration

- **Interviewer Dashboard Section**: Added `Recommended Interview Preparation & Next Actions` card above upcoming interviews.
- **Dynamic Elements**:
  - Priority badges (`CRITICAL`, `HIGH`, `MEDIUM`, `LOW`).
  - Category badges (`UPCOMING_INTERVIEW_PREPARATION`, `INTERVIEW_FEEDBACK_DEADLINE`, `INTERVIEW_WORKFLOW_BLOCKER`).
  - Action deep-links to Dossier (`/app/interviewer/interview-details/?id=...`) and Feedback (`/app/interviewer/feedback/?id=...`).
  - Dismiss button hooked to `/api/v1/recommendations/interview-prep/{id}/dismiss`.
  - Filter by priority dropdown (`ALL`, `CRITICAL`, `HIGH`, `MEDIUM`).
  - Empty, loading, and error state handling.

---

## 14. Role-Based Access Control & Security Controls

- **Tenant Isolation**: Principal company membership validated on all queries.
- **Interviewer Isolation**: An interviewer cannot view dossiers for interviews where `interview.interviewer_id != principal.id`.
- **Candidate Privacy**: Only authorized professional candidate data (headline, summary, skills, experience) is surfaced for the interview context. Private documents and unpermitted data are not exposed.
- **Tamper Prevention**: Principal ID extracted exclusively from JWT / `UserPrincipal`.

---

## 15. Testing & Verification Results

### Java Test Execution
Command: `./mvnw.cmd test -Dtest="com.hyrrapp.modules.recommendation.**.*Test"`
- **Tests run**: **316**
- **Failures**: **0**
- **Errors**: **0**
- **Skipped**: **0**
- **Result**: **BUILD SUCCESS**

Specific Module 20 Test Coverage:
1. `InterviewPrepRecommendationServiceTest`:
   - `testDetectUpcomingInterviewPreparationCritical` — PASS
   - `testDetectOverdueInterviewFeedbackCritical` — PASS
   - `testDetectMissingMeetingLinkBlocker` — PASS
   - `testGetInterviewPreparationDossier` — PASS
   - `testUpdatePrepChecklist` — PASS
   - `testGetInterviewPrepOverview` — PASS
   - `testDismissRecommendationSuppression` — PASS
   - `testRejectUnauthorizedInterviewerAccess` — PASS
2. `InterviewPrepRecommendationControllerTest`:
   - `testGetRecommendations_Success` — PASS
   - `testGetPreparationDossier_Success` — PASS
   - `testGetOverview_Success` — PASS
   - `testUpdateChecklist_Success` — PASS
   - `testDismissRecommendation_Success` — PASS
   - `testGetHiringManagerDecisions_Success` — PASS

### Frontend JavaScript Contract Test Execution
Command: `node --test src/test/javascript/*.test.mjs`
- **Total JS tests run**: **187**
- **Failures**: **0**
- **Module 20 Specific Tests**:
  - `Module 20: Interview Preparation Recommendations feed returns prioritized actions with INTERVIEW_PREPARATION_PRIORITY score type` — PASS
  - `Module 20: Interview Preparation Dossier returns candidate briefing, tailored questions, rubric, and checklist` — PASS
  - `Module 20: Preparation Checklist PATCH endpoint toggles checklist items and marks completion` — PASS
  - `Module 20: Interview Prep Overview returns operational metrics and next spotlight interview` — PASS
  - `Module 20: Recommendation dismissal endpoint properly sends POST request` — PASS

---

## 16. Build Results

Command: `./mvnw.cmd compile`
- **Status**: **SUCCESS**
- **Compiling**: 2012 source files with javac [debug parameters release 21]
- **Warnings**: 0 compilation errors (only standard deprecation warnings from legacy post-processors)

---

## 17. Known Limitations

- Real-time STOMP push notifications for urgent interview preparation SLA breaches are handled through standard periodic polling and event listeners; WebSocket STOMP push integration is scheduled for Module 33.
- Advanced natural language dynamic question generation using generative LLM adapters will be augmented in Phase 5 without modifying the core rubric structure established here.

---

## 18. Next Module

- **Next Module Number**: **Module 21**
- **Next Module Name**: **Multi-Factor Recommendation Scoring & Weighting Engine**
- **Roadmap Phase**: Phase 5 — Advanced Ranking, Explanations & Feedback Loops
