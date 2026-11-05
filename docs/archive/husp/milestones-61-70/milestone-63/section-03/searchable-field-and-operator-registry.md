# HirrApp Unified Search Platform (HUSP) — Module 63
## Searchable Field and Operator Registry Specification

### 1. Overview
The Searchable Field and Operator Registry provides a deterministic, typed catalog of all searchable attributes across the HirrApp recruitment platform. It dictates which fields are queryable, what types of values they accept, which comparison operators are mathematically and semantically valid for each type, and which roles are authorized to access them.

### 2. Supported Field Types (`QueryBuilderFieldType`)

| Field Type | Description | Example Target Attributes | Permitted Operators |
| :--- | :--- | :--- | :--- |
| `TEXT` | Free-form or structured text strings | `title`, `name`, `headline`, `department` | `EQUALS`, `NOT_EQUALS`, `CONTAINS`, `NOT_CONTAINS`, `STARTS_WITH`, `EXISTS`, `NOT_EXISTS` |
| `NUMBER` | Quantitative integer or decimal values | `experience`, `activeJobsCount`, `relevanceScore` | `EQUALS`, `NOT_EQUALS`, `GREATER_THAN`, `GREATER_THAN_OR_EQUAL`, `LESS_THAN`, `LESS_THAN_OR_EQUAL`, `BETWEEN`, `EXISTS`, `NOT_EXISTS` |
| `DATE` | ISO-8601 calendar date or timestamp | `postedAt`, `updatedAt`, `lastActiveAt` | `EQUALS`, `NOT_EQUALS`, `GREATER_THAN`, `GREATER_THAN_OR_EQUAL`, `LESS_THAN`, `LESS_THAN_OR_EQUAL`, `BETWEEN`, `EXISTS`, `NOT_EXISTS` |
| `BOOLEAN` | Binary flag values | `verified`, `remoteEligible`, `easyApply` | `EQUALS`, `NOT_EQUALS`, `EXISTS`, `NOT_EXISTS` |
| `MULTI_VALUE`| Array or collection of strings/tokens | `skills`, `locations`, `tags`, `certifications` | `EQUALS`, `CONTAINS`, `CONTAINS_ALL`, `CONTAINS_ANY`, `EXCLUDES`, `EXISTS`, `NOT_EXISTS` |
| `LOCATION` | Geographical names or coordinates | `location`, `city`, `workLocation` | `EQUALS`, `CONTAINS`, `STARTS_WITH`, `EXISTS`, `NOT_EXISTS` |
| `RANGE` | Explicit low/high interval bounds | `salaryRange`, `experienceRange` | `BETWEEN`, `EXISTS`, `NOT_EXISTS` |

### 3. Comparison Operators Catalog (`QueryBuilderOperator`)

```java
public enum QueryBuilderOperator {
    EQUALS("="),
    NOT_EQUALS("!="),
    CONTAINS("contains"),
    NOT_CONTAINS("does not contain"),
    STARTS_WITH("starts with"),
    GREATER_THAN(">"),
    GREATER_THAN_OR_EQUAL(">="),
    LESS_THAN("<"),
    LESS_THAN_OR_EQUAL("<="),
    BETWEEN("between"),
    IN("in"),
    NOT_IN("not in"),
    CONTAINS_ALL("contains all"),
    CONTAINS_ANY("contains any"),
    EXCLUDES("excludes"),
    EXISTS("is not empty"),
    NOT_EXISTS("is empty");
    ...
}
```

### 4. Domain Field Catalogs

#### 4.1. `JOB` Domain
- `title` (`TEXT`): Job requisition title (e.g., "Senior Java Backend Engineer").
- `company` (`TEXT`): Hiring organization name.
- `department` (`TEXT`): Organizational department (e.g., "Engineering", "Sales").
- `location` (`LOCATION`): Primary office or candidate location.
- `skills` (`MULTI_VALUE`): Required technical competencies (e.g., `["Java", "Spring Boot", "PostgreSQL"]`).
- `experience` (`NUMBER`): Minimum years of professional experience required.
- `salaryMin` (`NUMBER`, requires Recruiter/Admin): Minimum base compensation.
- `salaryMax` (`NUMBER`, requires Recruiter/Admin): Maximum base compensation.
- `employmentType` (`TEXT`): `FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`.
- `workMode` (`TEXT`): `REMOTE`, `HYBRID`, `ONSITE`.
- `postedAt` (`DATE`): Requisition publication timestamp.
- `status` (`TEXT`): Requisition lifecycle state (`ACTIVE`, `PAUSED`, `DRAFT`, `CLOSED`).

#### 4.2. `CANDIDATE` Domain
- `name` (`TEXT`): Candidate professional name.
- `headline` (`TEXT`): Professional headline or summary.
- `location` (`LOCATION`): Candidate residence location.
- `skills` (`MULTI_VALUE`): Verified technical skills.
- `experience` (`NUMBER`): Total years of professional experience.
- `noticePeriod` (`NUMBER`, requires Recruiter/Admin): Notice duration in days.
- `salaryExpectation` (`NUMBER`, requires Recruiter/Admin): Candidate's expected compensation.
- `candidateStatus` (`TEXT`, requires Recruiter/Admin): Active pipeline state (`ACTIVE`, `INTERVIEWING`, `OFFERED`, `REJECTED`).

#### 4.3. `COMPANY` Domain
- `name` (`TEXT`): Registered legal or brand company name.
- `industry` (`TEXT`): Primary industry domain (e.g., "Software", "Fintech").
- `location` (`LOCATION`): Corporate headquarters location.
- `companySize` (`TEXT`): Employee headcount tier (`1-10`, `11-50`, `51-200`, `201-1000`, `1000+`).
- `verified` (`BOOLEAN`): Corporate identity verification badge.
- `activeJobsCount` (`NUMBER`): Count of published open jobs.

#### 4.4. `DOCUMENT` Domain
- `title` (`TEXT`): Document title or filename.
- `documentType` (`TEXT`): `RESUME`, `PORTFOLIO`, `COVER_LETTER`, `POLICY`.
- `author` (`TEXT`): Creator or candidate identifier.
- `createdAt` (`DATE`): Upload timestamp.

### 5. Role-Based Field Filtering Rules
When a client requests the field catalog via `GET /api/v1/search/query-builder/fields?domain=CANDIDATE`:
- If the caller possesses `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, or `SUPER_ADMIN`, all candidate fields are returned including `salaryExpectation`, `noticePeriod`, and `candidateStatus`.
- If the caller possesses `CANDIDATE` or standard `USER` role, privileged fields are stripped from the response list.
- During query validation, if a non-privileged user submits a condition on a restricted field, validation throws `QueryBuilderValidationException("Access denied: field '" + field + "' requires recruiter or admin privileges.")`.

