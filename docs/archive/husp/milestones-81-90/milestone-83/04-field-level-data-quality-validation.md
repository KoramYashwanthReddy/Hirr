# HUSP Module 83: Search Index Freshness and Data Quality Monitoring

## Document 04 — Field-Level Data Quality Validation & Schema Divergence

---

### 1. Scope of Field Validation

Even when documents exist in both PostgreSQL and OpenSearch with synchronized versions, schema divergence or faulty transformation logic can corrupt individual searchable fields. 

Module 83 executes deep **Field-Level Data Quality Verification** across all core recruitment entity categories:

| Category | Authoritative Fields (PostgreSQL) | Indexed Fields (OpenSearch) | Criticality |
| :--- | :--- | :--- | :--- |
| **PEOPLE** | `current_title`, `skills[]`, `experience_years`, `location`, `work_mode`, `clearance` | `title`, `skills`, `totalExperienceYears`, `location.city`, `workArrangement`, `clearanceLevel` | **CRITICAL** |
| **JOB** | `title`, `department`, `employment_type`, `required_skills[]`, `min_experience`, `salary_max` | `jobTitle`, `department`, `employmentType`, `requiredSkills`, `minExperience`, `maxSalary` | **CRITICAL** |
| **COMPANY** | `name`, `industry`, `headquarters`, `verified`, `tier` | `companyName`, `industry`, `headquarters`, `isVerified`, `tier` | **HIGH** |
| **SKILL** | `canonical_name`, `category`, `synonyms[]`, `standardized_id` | `skillName`, `skillCategory`, `synonyms`, `skillId` | **MEDIUM** |

---

### 2. Discrepancy Evaluation Matrix

For each field comparison, the verification engine produces a `FieldDifferenceDto`:

```json
{
  "fieldName": "skills",
  "sourceValue": ["Java", "Spring Boot", "OpenSearch", "AWS"],
  "indexedValue": ["Java", "Spring Boot", "AWS"],
  "severity": "HIGH",
  "impactDescription": "Search for 'OpenSearch' fails to match candidate due to missing skill tag in projection."
}
```

```mermaid
flowchart LR
    subgraph Transformation [Projection Transformer Pipeline]
        RawPG[PostgreSQL Canonical Entity] --> Normalizer[Data Normalizer]
        Normalizer --> Mapper[OpenSearch Document Builder]
        Mapper --> Doc[Indexed Document]
    end

    subgraph Validator [Field Quality Validator]
        RawPG -.-> FieldDiff[Bi-Directional Comparator]
        Doc -.-> FieldDiff
        FieldDiff --> Classify{Mismatch Found?}
        Classify -- Yes --> SeverityEval[Evaluate Severity & Query Impact]
        SeverityEval --> Finding[Emit FIELD_MISMATCH Finding]
        Classify -- No --> Pass[Field Parity Verified]
    end
```

---

### 3. Normalization & Type Coercion Rules

To avoid false-positive findings due to serialization differences:
1. **Case & Trim Normalization**: String scalars are trimmed and evaluated case-insensitively unless case-sensitivity is explicitly preserved.
2. **Set Semantics for Arrays**: Array fields (such as `skills` or `certifications`) are compared as mathematical sets, ignoring order unless order represents priority.
3. **Date/Time Truncation**: Timestamps are truncated to millisecond precision to accommodate PostgreSQL microsecond vs OpenSearch millisecond timestamps.
4. **Numeric Equivalency**: Integers and floats (e.g. `experienceYears: 5` vs `5.0`) are compared as numeric values within an epsilon of $10^{-4}$.

