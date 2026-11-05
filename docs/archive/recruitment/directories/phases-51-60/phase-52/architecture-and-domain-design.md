# Module 52 — Architecture & Domain Design

## 1. Domain Model Overview

Module 52 organizes candidate preparation into five cohesive domain pillars:
1. **Preparation Plans (`CandidateInterviewPrepPlan`)**:
   - Represents a candidate's structured preparation plan.
   - May be standalone (general prep) or linked to a canonical `JobApplication` and scheduled `Interview`.
   - Maintains an independent plan lifecycle (`NOT_STARTED` -> `IN_PROGRESS` -> `COMPLETED` / `ARCHIVED`).
   - Carries candidate priority (`LOW`, `NORMAL`, `HIGH`, `URGENT`) and target completion deadlines.
2. **Actionable Checklists (`CandidateInterviewPrepChecklistItem`)**:
   - Represents granular preparation items (e.g. "Review CAP Theorem", "Test Webcam").
   - Categorized into `TECHNICAL`, `BEHAVIORAL`, `COMPANY_RESEARCH`, `QUESTIONS_FOR_INTERVIEWER`, `LOGISTICS_EQUIPMENT`, `GENERAL`.
   - Percentage progress is strictly computed on demand from persisted items: `Math.round((completedItems / totalItems) * 100)`.
3. **Practice Tracker (`CandidateInterviewPracticeSession`)**:
   - Manual log of preparation sessions (mock interviews, whiteboard drills, STAR stories rehearsal).
   - Tracks duration in minutes, topics covered, and personal reflections.
   - Includes a personal self-reported confidence metric (`LOW`, `MEDIUM`, `HIGH`) explicitly treated as candidate self-reflection, never used as an evaluative scoring metric.
4. **Curated Resource Library (`InterviewPrepResource` & `CandidatePrepResourceBookmark`)**:
   - Curated articles, architecture blueprints, external guides, and checklist templates.
   - Candidates can search, filter by category and resource type, and bookmark favorite guides.
5. **Confidential Notes (`CandidateInterviewPrivateNote`)**:
   - Encapsulates private candidate research, compensation targets, and interview observations.
   - Strictly isolated to the candidate; inaccessible through any employer/recruiter endpoints.

---

## 2. Invariant Rules & Guardrails

| Invariant | Description |
|-----------|-------------|
| **Zero-AI Rule** | No AI-generated interview questions, AI coaching, or automated candidate scoring. All templates and resources are human-curated; all calculations are deterministic date and count arithmetic. |
| **Recruiter Isolation** | Prep plans, checklist items, practice sessions, and private notes are strictly candidate-owned and never joined into recruiter ATS queries or interview scorecards. |
| **Ownership Authorization** | Linking a plan or practice session to an application or interview validates that `application.getUser().getId().equals(candidate.getId())`. Any violation throws `AccessDeniedException` (HTTP 403). |
| **Centralized Entitlements** | Tier limits (Free: max 10 active plans, standard guides; Pro/Enterprise: unlimited plans, resource bookmarking, custom templates) are evaluated dynamically through `FeatureEntitlementMatrixService`. |
| **Resilience & Retention** | When an application or interview changes status (e.g., rescheduled, cancelled, rejected, hired), candidate preparation plans and practice history are permanently preserved. |

---

## 3. Entity-Relationship Diagram

```mermaid
erDiagram
    User ||--o{ CandidateInterviewPrepPlan : "owns"
    JobApplication ||--o{ CandidateInterviewPrepPlan : "references"
    Interview ||--o{ CandidateInterviewPrepPlan : "references"
    CandidateInterviewPrepPlan ||--o{ CandidateInterviewPrepChecklistItem : "contains"
    User ||--o{ CandidateInterviewPracticeSession : "logs"
    CandidateInterviewPrepPlan ||--o{ CandidateInterviewPracticeSession : "associated with"
    InterviewPrepResource ||--o{ CandidatePrepResourceBookmark : "bookmarked by"
    User ||--o{ CandidatePrepResourceBookmark : "maintains"
    User ||--o{ CandidateInterviewPrivateNote : "writes"
    CandidateInterviewPrepPlan ||--o{ CandidateInterviewPrivateNote : "associated with"
    User ||--o{ CandidateInterviewPrepTemplate : "authors"

    CandidateInterviewPrepPlan {
        bigint id PK
        bigint candidate_user_id FK
        bigint job_application_id FK
        bigint interview_id FK
        varchar title
        text description
        varchar priority
        varchar status
        timestamp target_completion_date
        timestamp completed_at
        varchar template_applied
        timestamp created_at
        timestamp updated_at
    }

    CandidateInterviewPrepChecklistItem {
        bigint id PK
        bigint plan_id FK
        bigint candidate_user_id FK
        varchar title
        text description
        varchar category
        boolean completed
        timestamp due_date
        int display_order
        timestamp completed_at
        timestamp created_at
        timestamp updated_at
    }

    CandidateInterviewPracticeSession {
        bigint id PK
        bigint candidate_user_id FK
        bigint plan_id FK
        bigint interview_id FK
        varchar title
        varchar practice_category
        timestamp session_date
        int duration_minutes
        text topics_practiced
        text personal_reflection
        varchar self_reported_confidence
        timestamp created_at
        timestamp updated_at
    }
```

