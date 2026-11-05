# Module 31 — Recommendation Domain and Data Sources

## 1. Supported Recommendation Domains

Module 31 supports six well-defined recommendation domains, categorized by consumer persona and recruitment lifecycle stage:

| Recommendation Domain | Consumer Persona | Primary Purpose | Required Entitlement (Recruiter) |
| :--- | :--- | :--- | :--- |
| `CANDIDATE_JOB_MATCH` | Candidate & Recruiter | Evaluates mutual compatibility between a candidate's verified background and a job requisition. | Candidate: Free / Public<br>Recruiter: `ADVANCED_SCREENING` |
| `APPLICATION_NEXT_STEP` | Candidate | Provides deterministic next-step guidance for each active job application. | Free / Public (Candidate workflow) |
| `CANDIDATE_CAREER_INSIGHT`| Candidate | Generates profile completion, skill inventory, and career preference recommendations. | Free / Public (Candidate workflow) |
| `RECRUITER_NEXT_ACTION` | Recruiter / Hiring Mgr | Prioritizes operational recruitment workflow obligations across active requisitions. | `HIRING_DECISION_WORKFLOW` or `APPLICATION_PIPELINE` |
| `INTERVIEW_FOLLOW_UP` | Candidate & Recruiter | Reminds candidates of upcoming interview rounds; reminds interviewers to submit scorecards. | `INTERVIEW_SCHEDULING` & `INTERVIEW_EVALUATION_SCORECARDS` |
| `PIPELINE_FOLLOW_UP` | Recruiter | Surfaces stalled applications awaiting review or interview scheduling. | `APPLICATION_PIPELINE` |

---

## 2. Canonical Data Sources

In strict compliance with the **reuse-first requirement**, Module 31 does not introduce duplicate candidate, job, or application entities. All recommendations are derived from canonical persistence tables:

```mermaid
classDiagram
    class UserProfile {
        +Long id
        +String headline
        +String aboutSummary
        +String city
        +String country
        +String currentPosition
    }

    class UserSkill {
        +Long id
        +Skill skill
        +Integer proficiencyLevel
        +Integer yearsOfExperience
    }

    class UserExperience {
        +Long id
        +String title
        +String companyName
        +Integer startYear
        +String startMonth
        +Integer endYear
        +String endMonth
        +Boolean currentlyWorking
    }

    class JobPosting {
        +Long id
        +Long companyId
        +String title
        +String requiredSkills
        +String preferredSkills
        +Integer minExperienceYears
        +String location
        +String workMode
        +String employmentType
    }

    class JobApplication {
        +Long id
        +Long userId
        +Long jobId
        +Long companyId
        +String jobTitle
        +String companyName
        +ApplicationStatus status
    }

    class Interview {
        +Long id
        +Long applicationId
        +Long companyId
        +LocalDateTime scheduledAt
        +InterviewStatus status
    }

    class JobOffer {
        +Long id
        +Long applicationId
        +Long candidateId
        +Long companyId
        +BigDecimal baseSalary
        +String currency
        +OfferStatus status
        +LocalDateTime expirationDate
    }

    UserProfile --> UserSkill : has
    UserProfile --> UserExperience : has
    JobPosting --> JobApplication : receives
    JobApplication --> Interview : conducts
    JobApplication --> JobOffer : results in
```

### Table Mapping

1. **Candidate Profile & Competency Tables**:
   - `user_profiles`: Headline, bio/summary, city, country, current title.
   - `user_skills`: Registered skills, verified proficiency, self-reported duration.
   - `user_experiences`: Chronological employment history, roles, duration calculation.
   - `user_job_preferences`: Stated work-mode preferences (`work_modes`), locations (`preferred_locations`), and job types (`employment_types`).
2. **Requisition & Application Tables**:
   - `job_postings`: Explicit required skills (`required_skills`), preferred skills (`preferred_skills`), minimum experience (`min_experience_years`), location, work mode (`work_mode`), and employment type.
   - `job_applications`: Application lifecycle status (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`).
3. **Interview & Offer Tables**:
   - `interviews`: Scheduled interview date/time (`scheduled_at`), round type, status (`SCHEDULED`, `COMPLETED`, `CANCELLED`, `RESCHEDULED`).
   - `job_offers`: Formal offer package, salary, currency, status (`EXTENDED`, `NEGOTIATION_IN_PROGRESS`, `ACCEPTED`, `DECLINED`), expiration date (`expiration_date`).

---

## 3. Data Integrity & Missing Data Rules

- **Zero Fabrication**: If a candidate has 0 skills listed, the engine records 0 matched skills. It never synthesizes assumed competencies from job titles or resumes.
- **Missing Requisition Constraints**: If a job posting does not specify preferred skills, the preferred skills factor is awarded full score (20.0 pts) with an explicit explanatory note that no preferred skills were mandated.
- **Fail-Safe Normalization**: All categorical string comparisons (locations, work modes, employment types) are normalized to uppercase, whitespace-trimmed tokens before comparison.

