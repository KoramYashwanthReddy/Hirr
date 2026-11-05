# Module 23: Evaluation Domain Model & Lifecycle

## 1. Executive Summary

The evaluation domain model establishes a clean separation between **Interview Coordination & Scheduling** (who meets whom and when) and **Interview Evaluation & Feedback** (how the candidate performed against competencies). 

Module 23 introduces versioned `Scorecard` and `ScorecardCriterion` entities, and extends `InterviewEvaluation` with structured criteria responses, rubric version binding, and a finite-state machine (`NOT_STARTED`, `DRAFT`, `SUBMITTED`, `REOPENED`, `SUPERSEDED`, `CANCELLED`).

---

## 2. Relational Domain Model

```
                companies (id)
                      ▲
                      │ company_id
                      │
                  scorecards ──────────────────────────────┐
                  ├── id (BIGSERIAL PK)                    │
                  ├── company_id (FK -> companies)         │
                  ├── title (VARCHAR)                      │
                  ├── round_type (VARCHAR)                 │
                  ├── version (INT)                        │
                  ├── status (DRAFT, PUBLISHED, ARCHIVED)  │
                  └── created_by_user_id (FK)              │
                      ▲                                    │
                      │ scorecard_id                       │
                      │                                    │
              scorecard_criteria                           │
              ├── id (BIGSERIAL PK)                        │
              ├── scorecard_id (FK)                        │
              ├── category (VARCHAR)                       │
              ├── name (VARCHAR)                           │
              ├── rating_scale_min / max (INT)             │
              ├── evaluation_guidance (TEXT)               │
              ├── is_required (BOOLEAN)                    │
              ├── requires_written_evidence (BOOLEAN)      │
              ├── min_evidence_length (INT)                │
              └── weight (NUMERIC)                         │
                                                           │
          interviews (id)                                  │
                 ▲                                         │
                 │ interview_id                            │
                 │                                         │
       interview_evaluations ◄─────────────────────────────┘
       ├── id (BIGSERIAL PK)
       ├── interview_id (FK -> interviews)
       ├── interviewer_id (FK -> users)
       ├── scorecard_id (FK -> scorecards)
       ├── scorecard_version (INT)
       ├── status (DRAFT, SUBMITTED, REOPENED)
       ├── is_locked (BOOLEAN)
       ├── overall_score (NUMERIC(3, 1))
       ├── recommendation (STRONG_HIRE, HIRE, CONSIDER, HOLD, NO_HIRE)
       ├── feedback (VARCHAR)
       ├── strengths (VARCHAR)
       ├── weaknesses_or_concerns (VARCHAR)
       ├── criterion_responses_json (TEXT)
       ├── version (BIGINT)
       ├── submitted_at / updated_at / reopened_at
       └── UNIQUE (interview_id, interviewer_id)
                 ▲
                 │ evaluation_id
                 │
       interview_evaluation_history
       ├── id (BIGSERIAL PK)
       ├── evaluation_id (FK)
       ├── version (INT)
       ├── overall_score / recommendation / feedback
       ├── criterion_responses_json
       ├── superseded_at (TIMESTAMP)
       ├── superseded_by_user_id (FK)
       └── reopen_reason (VARCHAR)
```

---

## 3. Evaluation State Machine & Transitions

```
               ┌───────────────────────────┐
               │        NOT_STARTED        │
               │  (Interview Scheduled)    │
               └─────────────┬─────────────┘
                             │ Evaluator opens scorecard
                             ▼
               ┌───────────────────────────┐
               │           DRAFT           │◄────────┐
               │ (Partial responses saved) │         │
               └─────────────┬─────────────┘         │
                             │ All criteria valid    │ Evaluator
                             │ + Evidence satisfied  │ resumes draft
                             ▼                       │
               ┌───────────────────────────┐         │
               │         SUBMITTED         │         │
               │    (is_locked = TRUE)     │         │
               └─────────────┬─────────────┘         │
                             │ Audited Reopening     │
                             │ by Recruiter/Admin    │
                             ▼                       │
               ┌───────────────────────────┐         │
               │         REOPENED          │─────────┘
               │   (Snapshot to History)   │
               └───────────────────────────┘
```

### Transition Specifications:
| From State | Action | Target State | Initiating Role | Invariants & Preconditions | Side Effects |
|:---|:---|:---|:---|:---|:---|
| `NOT_STARTED` | `SAVE_DRAFT` | `DRAFT` | Assigned Evaluator | Interview not cancelled; panel assignment verified | Creates draft in `interview_evaluation_drafts` |
| `DRAFT` | `SAVE_DRAFT` | `DRAFT` | Assigned Evaluator | Evaluation not locked | Updates draft JSON |
| `DRAFT` / `NOT_STARTED` | `SUBMIT` | `SUBMITTED` | Assigned Evaluator | All required criteria scored; evidence length $\ge$ min; recommendation present | Sets `is_locked = TRUE`; deletes draft; updates interview to `COMPLETED` if panel is done |
| `SUBMITTED` | `REOPEN` | `REOPENED` | Recruiter, Company Admin | Mandatory non-blank audit justification reason | Archives snapshot in `interview_evaluation_history`; unlocks evaluation |
| `REOPENED` | `RESUBMIT` | `SUBMITTED` | Assigned Evaluator | Criteria and evidence re-validated | Increments `version`; re-locks evaluation |

