# Module 17 — Screening Rule Model and Validation

## 1. Rule Model Schema

HirrApp structures screening criteria through an explicit, versioned, relational rubric model:

### 1.1 `JobScreeningCriteria` (Parent Entity)
- `id` (BIGINT PRIMARY KEY)
- `jobId` (BIGINT REFERENCES jobs(id))
- `companyId` (BIGINT NOT NULL REFERENCES companies(id))
- `version` (INTEGER NOT NULL DEFAULT 1)
- `title` (VARCHAR(200) NOT NULL)
- `description` (VARCHAR(2000))
- `minimumPassingScore` (DECIMAL(5, 2) DEFAULT 70.0)
- `isWeighted` (BOOLEAN NOT NULL DEFAULT TRUE)
- `isActive` (BOOLEAN NOT NULL DEFAULT TRUE)

### 1.2 `JobScreeningCriterionItem` (Item Entity)
- `id` (BIGINT PRIMARY KEY)
- `criteria` (ManyToOne -> `JobScreeningCriteria`)
- `name` (VARCHAR(200) NOT NULL)
- `category` (ENUM `ScreeningCriterionCategory`)
- `description` (VARCHAR(1000))
- `evaluationInstructions` (VARCHAR(2000))
- `isRequired` (BOOLEAN NOT NULL DEFAULT FALSE)
- `weight` (INTEGER NOT NULL DEFAULT 20)
- `minScore` (INTEGER NOT NULL DEFAULT 1)
- `maxScore` (INTEGER NOT NULL DEFAULT 5)
- `ruleType` (ENUM `CriterionRuleType`)
- `displayOrder` (INTEGER NOT NULL DEFAULT 0)

---

## 2. Supported Rule Types and Operators

| Rule Type (`CriterionRuleType`) | Supported Evaluation Semantics | Value Domain |
|:---|:---|:---|
| `PASS_FAIL` | Boolean qualification check. Binary matching of presence/absence or affirmative answer. | True (100%) / False (0%) |
| `NUMERIC_THRESHOLD` | Greater-than-or-equal comparison against minimum numerical threshold. | `candidateValue >= minScore` |
| `EXACT_MATCH` | Case-insensitive exact match of credential, title, or categorical answer. | String match |
| `RATING_SCALE` | Scaled scoring from `minScore` to `maxScore` mapped to percentage. | 1 to 5 scale (0%..100%) |

---

## 3. Supported Criterion Categories

| Category (`ScreeningCriterionCategory`) | Source Candidate Data | Evaluation Behavior |
|:---|:---|:---|
| `EXPERIENCE` | `CandidateProfileDto.totalYearsOfExperience` | Compares total years against threshold. |
| `SKILL` | `CandidateProfileDto.skills` | Searches profile skills list for exact/case-insensitive match. |
| `QUALIFICATION` | `CandidateProfileDto.educations` | Matches degree or field of study. Flags `NEEDS_REVIEW` if unverified equivalence. |
| `CERTIFICATION` | `CandidateProfileDto.certifications` | Verifies active professional certification matching name. |
| `WORK_AUTHORIZATION` | `JobApplication.formAnswersJson` / Profile | Checks citizen, permanent resident, or authorized status. |
| `LOCATION` | `CandidateProfileDto` city/country & preferences | Checks alignment with job location (or remote eligibility). |
| `QUESTION` | `JobApplication.formAnswersJson` | Parses structured answers to job-specific screening questions. |

---

## 4. Server-Side Rule Validation

When screening criteria are configured or updated via `POST /api/recruitment/screening/jobs/{jobId}/criteria`:
1. **Name Validation**: Every criterion item must have a non-null, non-blank name. Empty names are rejected with `BadRequestException` (HTTP 400).
2. **Weight Non-Negativity**: Item weights must be non-negative integers (`weight >= 0`).
3. **Threshold Sanity**: `minScore <= maxScore` is enforced. Rejection occurs if `minScore > maxScore`.
4. **Tenant Ownership**: The target job posting must belong to the authenticated user's company (`job.getCompanyId().equals(companyId)`).
5. **Expression Injection Prevention**: No SpEL, Java Reflection, or script engines are used. All rules execute through strictly typed, compiled Java switch statements.

