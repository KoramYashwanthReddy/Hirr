# HUSP Module 27 — Job Ranking Signal Registry

**Module:** 27 of 60  
**Phase:** 5 — Enterprise Relevance and Ranking  

---

## 1. Verified and Usable Signals (`JobRankingSignal`)

| Signal Enum | Source Field (`JobSearchResultDto`) | OpenSearch Path (`jobs-index-v1.json`) | Classification | Max Contribution |
|---|---|---|---|---|
| `RETRIEVAL_BASE_SCORE` | `score` | `_score` (multi-field BM25) | **Verified & Usable** (Required for numeric ranking) | `10,000.0` |
| `JOB_TITLE_MATCH` | `title` | `title` / `title.raw` | **Verified & Usable** (`+2.50` phrase, `+1.00` token up to `+2.00`, `+0.75` synonym) | `+2.50` |
| `REQUIRED_SKILLS_MATCH` | `skills` | `attributes.skills` / `attributes.skillsText` | **Verified & Usable** (`+1.50` primary skill, `+0.75` synonym skill) | `+4.50` |
| `CONTEXTUAL_ATTRIBUTE_ALIGNMENT` | `department`, `location`, `workMode`, `employmentType`, `experienceLevel` | `attributes.department`, `attributes.location`, `attributes.workMode`, `attributes.employmentType`, `attributes.experienceLevel` | **Verified & Usable** (`+0.75` department + `+0.50` secondary context) | `+1.25` |
| `DESCRIPTION_QUERY_MATCH` | `description` | `content` | **Verified & Usable** (`+0.50` when populated on DTO and matching query token) | `+0.50` |

---

## 2. Present in Schema — Excluded from Relevance Boosting (`NON_RELEVANCE_JOB_FIELDS`)

| Field | Classification | Reason Excluded from Query-Relevance Boosting |
|---|---|---|
| `status` | **Mandatory Lifecycle Gate** | Enforces `ACTIVE` eligibility; non-`ACTIVE` jobs are excluded/invalidated rather than ranked |
| `salaryMin`, `salaryMax`, `currency` | **Filter & Explicit Sort Only** | Higher compensation does not mean higher query match (`salary_desc` / `salary_asc` handle explicit salary sorting) |
| `postedAt` | **Explicit Sort Only** | Handled by `date_desc` / `date_asc`; unconditional recency boosting is not applied |
| `easyApply` | **Filter Only** | Application convenience is not query-to-job relevance |
| `applicantCount` | **Explicit Sort Only** | Popularity is not query-to-job relevance (`applicants_desc` handles explicit popularity sorting) |
| `companyName`, `companyId` | **Retrieval & Filter Only** | Searchable in retrieval and filterable via `company`/`companyId`; not boosted post-retrieval to avoid employer brand/pedigree bias |

---

## 3. Missing / Unverified or Prohibited Signals (`PROHIBITED_OR_UNSUPPORTED_SIGNALS`)

- **Missing / Unverified in Job Schema**: `responsibilities` (stored inside `description`/`content`, not a separate mapped field), `educationRequirements` (not present in `jobs-index-v1.json` or `JobSearchProjection`).
- **Prohibited Commercial Signals**: `subscriptionTier`, `paidPromotion`, `sponsoredBoost`, `advertisingWeight`, `featuredPlacement`, `commercialPriority`.
- **Prohibited Candidate / Privacy Signals**: `candidateId`, `gender`, `age`, `ethnicity`, `religion`, `disability`.

