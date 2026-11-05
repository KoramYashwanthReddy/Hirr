# Module 54: Candidate Rediscovery & Saved Cohorts

## 1. Overview
HirrApp's Candidate Rediscovery and Saved Cohorts capability solves the "lost applicant" dilemma in corporate recruiting. Enterprise recruitment teams often receive thousands of qualified applicants who fall just short of a single opening or whose timing was mismatched.

Module 54 provides deterministic tools to systematically rediscover and re-engage these candidates while upholding the **Zero-AI mandate**.

---

## 2. Dynamic vs. Static Cohorts

| Dimension | Dynamic Cohorts | Static Cohorts |
|---|---|---|
| **Mechanism** | Stores parameterized search criteria as JSON in `search_criteria_json`. | Tied directly to a designated `pool_id`. |
| **Execution** | Runs a live deterministic query across all eligible candidates. | Returns the current active members of the associated talent pool. |
| **Membership** | Fluid: as new applicants apply or candidates update skills, membership dynamically updates. | Controlled: members only enter or leave via explicit recruiter actions or automated pipeline rules. |
| **Consent Check** | Re-evaluates every candidate against `UserProfilePrivacy` upon every execution. | Re-evaluates privacy preferences upon retrieval and marks masked fields. |

---

## 3. Cohort Search Criteria Parameters

Dynamic cohorts support granular, rule-based filtering:
```json
{
  "keywords": "Distributed Systems Architect",
  "skills": ["Java", "Spring Boot", "Kafka"],
  "location": "Bengaluru",
  "workMode": "HYBRID",
  "minYearsExperience": 8,
  "maxYearsExperience": 15,
  "appliedBeforeDays": 180,
  "pastApplicationOutcome": "REJECTED",
  "tag": "silver-medalist"
}
```

### Deterministic Application Status Filters:
- `ANY`: Filters strictly for candidates who have previously submitted at least one application to this company.
- `REJECTED`: Targets "Silver Medalists" who reached interview stages in past requisitions but were not extended an offer.
- `OFFER_DECLINED`: Identifies candidates who were extended an offer but declined (e.g. for re-engagement when compensation bands adjust).
- `NONE`: Surfaces only open-market candidates who currently signal active recruiter availability but have no application history with the company.

