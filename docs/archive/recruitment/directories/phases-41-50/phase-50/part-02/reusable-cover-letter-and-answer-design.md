# Reusable Cover Letters & Canonical Application Answers

## 1. Reusable Cover Letters (`candidate_cover_letters`)
Cover letters are frequently rewritten from scratch by candidates, leading to fatigue and submission friction. The Career Passport introduces a dedicated cover letter repository.

### 1.1 Data Model
```sql
CREATE TABLE candidate_cover_letters (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(150) NOT NULL,
    content TEXT NOT NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### 1.2 Default Management
Only one cover letter per candidate may be flagged as `is_default = TRUE`.
When a candidate designates a draft as default, an atomic query clears any previous default flag:
```sql
UPDATE candidate_cover_letters SET is_default = false WHERE user_id = :userId;
```
If a candidate deletes their default letter, the system automatically promotes the most recently updated remaining letter to default.

---

## 2. Reusable Application Answers (`candidate_reusable_answers`)
Many job applications ask repetitive screening questions regarding legal eligibility, work authorization, notice periods, and salary requirements.

### 2.1 Canonical Key Mapping
| Standard Field Key | Description | Category | Example Value |
|---|---|---|---|
| `work_authorization` | Legal work eligibility | `ELIGIBILITY` | "Authorized to work in US without sponsorship." |
| `visa_sponsorship` | Requirement for employer visa sponsorship | `ELIGIBILITY` | "No sponsorship required." |
| `notice_period` | Availability to start new employment | `PREFERENCES` | "2 weeks standard notice." |
| `willing_to_relocate` | Relocation willingness | `PREFERENCES` | "Open to relocation to SF Bay Area or NYC." |
| `salary_expectation` | Target compensation range | `SALARY` | "$200,000 - $230,000 Base Salary" |
| `remote_preference` | Work arrangement preference | `PREFERENCES` | "Hybrid or Fully Remote" |

### 2.2 Normalization Engine
All keys are automatically trimmed and normalized to lowercase on persistence (`questionKey.trim().toLowerCase()`).
When an application form presents questions with matching keys (e.g. `work_authorization`, `WORK_AUTHORIZATION`), the prefill engine matches them seamlessly.
Candidates can edit or delete saved answers at any time.

