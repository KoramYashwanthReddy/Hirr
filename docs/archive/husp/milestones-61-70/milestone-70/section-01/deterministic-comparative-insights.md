# HUSP Module 70 — Deterministic Comparative Insights

## 1. Principles of Comparative Insight Generation

Section 9 of the Module 70 specification mandates the generation of **factual, evidence-based comparative insights** across selected candidate search results.

### Core Safeguards:
1. **Strictly Deterministic**: Derived directly from set-theoretic overlaps, arithmetic comparisons, and status evaluations.
2. **Zero Subjectivity**: Free of personality assertions, cultural fit claims, or predictive performance speculation.
3. **Zero Automatic Selection**: The system highlights comparative facts (e.g. overlap, leadership in experience, missing data) but leaves candidate selection and hiring decisions exclusively to authorized human recruiters.
4. **Zero Demographic Attributes**: Insights strictly evaluate skills, experience years, education, and certifications; demographic characteristics are completely banned.

---

## 2. Standardized Insight Types

| Insight Type | Trigger Condition | Example Output |
|:---|:---|:---|
| **`SHARED_STRENGTH`** | A required or preferred skill/competency is possessed by 100% of candidates in the cohort. | *"Shared Core Skill: Java — All 3 candidates in the comparison cohort satisfy the requirement for 'Java'."* |
| **`UNIQUE_DIFFERENTIATOR`** | A required or preferred skill is possessed by exactly one candidate in the cohort. | *"Unique Skill Differentiator: Kubernetes — Alice Developer is the only candidate in the cohort possessing recorded experience with 'Kubernetes'."* |
| **`COMMON_GAP`** | A mandatory job requirement is missing across all candidates in the cohort. | *"Common Requirement Gap: Docker — No candidate in the cohort has recorded evidence for required skill 'Docker'."* |
| **`EXPERIENCE_ADVANTAGE`**| A candidate has the highest verified relevant experience in the cohort. | *"Experience Leader: Bob Architect — Bob Architect has the highest recorded relevant experience (8.0 years vs 6.0 cohort avg)."* |
| **`DATA_GAP`** | A candidate's profile lacks recorded data for a required evaluation dimension. | *"Unrecorded Profile Data: Charlie Coder — Charlie Coder has missing or unverified educational qualification data in their public profile."* |
| **`CERTIFICATION_VERIFIED`**| A candidate possesses verified external professional certifications. | *"Verified Certification: Alice Developer — Alice Developer possesses 1 verified certification (CKA Kubernetes)."* |
| **`ELIGIBILITY_SUMMARY`** | Factual summary of cohort eligibility compliance outcomes. | *"Cohort Eligibility Assessment — 2 of 3 candidates meet all mandatory eligibility criteria for 'Senior Backend Engineer'."* |

---

## 3. Insight Generation Algorithm

The generator executes in `CandidateComparisonEvaluationEngine.java`:

```java
// 1. Compute skill possession across cohort
Map<String, List<Long>> skillPossessors = new LinkedHashMap<>();
for (CandidateSearchProjection c : candidates) {
    Long cId = c.getId();
    for (SkillMatchItemDto m : skillResults.get(cId).getMatches()) {
        if (m.getMatchStatus() == SkillMatchStatus.MATCHED) {
            skillPossessors.computeIfAbsent(m.getJobSkill(), k -> new ArrayList<>()).add(cId);
        }
    }
}

// 2. Identify 100% Shared Skills
for (Map.Entry<String, List<Long>> entry : skillPossessors.entrySet()) {
    if (entry.getValue().size() == cohortSize) {
        insights.add(buildSharedStrengthInsight(entry.getKey(), entry.getValue()));
    }
}

// 3. Identify Unique Differentiators (Count == 1)
for (Map.Entry<String, List<Long>> entry : skillPossessors.entrySet()) {
    if (entry.getValue().size() == 1) {
        insights.add(buildUniqueDifferentiatorInsight(entry.getKey(), entry.getValue().get(0)));
    }
}

// 4. Identify Common Requisition Gaps (Count == 0)
for (String reqSkill : allRequiredSkills) {
    if (!skillPossessors.containsKey(reqSkill) || skillPossessors.get(reqSkill).isEmpty()) {
        insights.add(buildCommonGapInsight(reqSkill));
    }
}

// 5. Evaluate Experience Leadership & Data Gaps
...
```

Every insight provides:
- Categorized `type` (`ComparativeInsightType`)
- Affected `dimension` (`ComparisonEvaluationDimension`)
- Human-readable `title` and `description`
- List of associated candidate IDs and names
- Factual audit `evidence` string

