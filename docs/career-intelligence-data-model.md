# MODULE 38 — CAREER INTELLIGENCE & RECOMMENDATION ANALYTICS DATA MODEL

**Service:** `services/hyrrapp-recommendation-service` (Port 8087)  
**Database:** Dedicated `hyrrapp_recommendation_db` boundary  
**Foreign Keys:** Zero cross-service foreign keys. Scalar IDs only (`candidateId`, `jobId`, `companyId`).  

---

## 1. Schema Tables Overview

The Module 38 schema extends the recommendation service with 4 dedicated tables:

```
+-----------------------------------+
|         candidate_skills          |
+-----------------------------------+
| id (PK)                           |
| candidate_id (scalar)             |
| skill_name                        |
| normalized_name                   |
| category                          |
| proficiency_level                 |
| years_of_experience               |
| is_primary                        |
| verification_status               |
| evidence_source                   |
| last_used_year                    |
| created_at, updated_at            |
+-----------------------------------+
               |
               v
+-----------------------------------+     +-----------------------------------+
|    career_readiness_snapshots     |     |        skill_market_trends        |
+-----------------------------------+     +-----------------------------------+
| id (PK)                           |     | id (PK)                           |
| candidate_id (scalar)             |     | skill_name (unique)               |
| job_id (scalar, nullable)         |     | normalized_name (unique)          |
| target_role                       |     | category                          |
| readiness_score                   |     | demand_score                      |
| readiness_level                   |     | job_postings_count                |
| required_skills_coverage          |     | growth_rate_percentage            |
| preferred_skills_coverage         |     | demand_level                      |
| matched_skills_count              |     | co_occurring_skills               |
| missing_skills_count              |     | last_updated_at                   |
| partial_skills_count              |     +-----------------------------------+
| algorithm_version                 |
| explanation                       |
| calculated_at                     |
+-----------------------------------+

+-----------------------------------+
| recommendation_metric_aggregates  |
+-----------------------------------+
| id (PK)                           |
| algorithm_version                 |
| reporting_window ('7d'..'all-time')
| total_generated                   |
| total_delivered                   |
| unique_viewed                     |
| saved_count                       |
| apply_starts                      |
| applications_submitted            |
| delivery_rate                     |
| view_rate                         |
| save_rate                         |
| application_conversion_rate       |
| calculated_at                     |
+-----------------------------------+
```

---

## 2. Table Specifications

### 2.1 `candidate_skills`
Stores candidate skill inventory with proficiency, experience duration, and verification status.
* `id BIGSERIAL PRIMARY KEY`
* `candidate_id BIGINT NOT NULL`
* `skill_name VARCHAR(100) NOT NULL`
* `normalized_name VARCHAR(100) NOT NULL`
* `category VARCHAR(50) NOT NULL DEFAULT 'TECHNICAL'`
* `proficiency_level VARCHAR(30) NOT NULL DEFAULT 'INTERMEDIATE'` (`BEGINNER`, `INTERMEDIATE`, `ADVANCED`, `EXPERT`)
* `years_of_experience NUMERIC(4, 1) DEFAULT 1.0`
* `is_primary BOOLEAN NOT NULL DEFAULT FALSE`
* `verification_status VARCHAR(50) NOT NULL DEFAULT 'DECLARED'` (`DECLARED`, `EVIDENCE_SUPPORTED`, `ASSESSED`, `VERIFIED`)
* `evidence_source VARCHAR(255)`
* `last_used_year INT`
* `created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
* `updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
* **Constraints:** `CONSTRAINT uk_cand_skill_norm UNIQUE (candidate_id, normalized_name)`
* **Indexes:** `idx_cand_skills_cand_id`, `idx_cand_skills_normalized`, `idx_cand_skills_cat`.

### 2.2 `career_readiness_snapshots`
Immutable audit trail of calculated career readiness and job skill-gap evaluations.
* `id BIGSERIAL PRIMARY KEY`
* `candidate_id BIGINT NOT NULL`
* `job_id BIGINT`
* `target_role VARCHAR(150)`
* `readiness_score NUMERIC(5, 2) NOT NULL`
* `readiness_level VARCHAR(50) NOT NULL` (`EXCELLENT`, `STRONG`, `ADVANCING`, `DEVELOPING`, `INSUFFICIENT_DATA`)
* `required_skills_coverage NUMERIC(5, 2)`
* `preferred_skills_coverage NUMERIC(5, 2)`
* `matched_skills_count INT NOT NULL DEFAULT 0`
* `missing_skills_count INT NOT NULL DEFAULT 0`
* `partial_skills_count INT NOT NULL DEFAULT 0`
* `algorithm_version VARCHAR(50) NOT NULL DEFAULT 'v2.1-deterministic'`
* `explanation TEXT`
* `calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
* **Indexes:** `idx_crs_cand_calculated`, `idx_crs_cand_job`.

### 2.3 `skill_market_trends`
Market-wide frequency and demand indicators aggregated from active job requisitions.
* `id BIGSERIAL PRIMARY KEY`
* `skill_name VARCHAR(100) NOT NULL UNIQUE`
* `normalized_name VARCHAR(100) NOT NULL UNIQUE`
* `category VARCHAR(50) NOT NULL DEFAULT 'TECHNICAL'`
* `demand_score INT NOT NULL DEFAULT 50`
* `job_postings_count INT NOT NULL DEFAULT 0`
* `growth_rate_percentage NUMERIC(5, 2) DEFAULT 0.0`
* `demand_level VARCHAR(30) NOT NULL DEFAULT 'MEDIUM'` (`HIGH`, `MEDIUM`, `EMERGING`, `LOW`)
* `co_occurring_skills VARCHAR(1000)`
* `last_updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
* **Indexes:** `idx_smt_demand_score`, `idx_smt_normalized`.

### 2.4 `recommendation_metric_aggregates`
Pre-aggregated recommendation telemetry across reporting windows.
* `id BIGSERIAL PRIMARY KEY`
* `algorithm_version VARCHAR(50) NOT NULL`
* `reporting_window VARCHAR(30) NOT NULL` (`7d`, `30d`, `90d`, `all-time`)
* `total_generated BIGINT NOT NULL DEFAULT 0`
* `total_delivered BIGINT NOT NULL DEFAULT 0`
* `unique_viewed BIGINT NOT NULL DEFAULT 0`
* `saved_count BIGINT NOT NULL DEFAULT 0`
* `apply_starts BIGINT NOT NULL DEFAULT 0`
* `applications_submitted BIGINT NOT NULL DEFAULT 0`
* `delivery_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.0`
* `view_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.0`
* `save_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.0`
* `application_conversion_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.0`
* `calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
* **Constraints:** `CONSTRAINT uk_rec_metric_ver_window UNIQUE (algorithm_version, reporting_window)`
* **Indexes:** `idx_rma_window`.

---

## 3. Data Integrity & Invariants

1. **Zero Port 5432 Invariant:** No direct queries, migrations, or connections ever touch PostgreSQL port 5432.
2. **Scalar Ownership:** No cross-service `@ManyToOne` or `@JoinColumn` associations exist in any recommendation entity.
3. **Idempotent Normalization:** All skill comparisons operate against `normalized_name` to prevent case/whitespace discrepancies.
