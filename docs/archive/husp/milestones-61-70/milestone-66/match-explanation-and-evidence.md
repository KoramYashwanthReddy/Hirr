# Module 66: Match Explanation and Traceable Evidence

## 1. Compliance, Explainability, and Audit Trails

Regulatory compliance and ethical recruitment standards demand that automated or algorithmic screening decisions be completely explainable. "Black-box" scoring without transparent justification is prohibited.

Module 66 produces a structured **Evidence Item** (`SkillMatchItemDto`) for every single requirement in a job requisition, detailing exactly how the determination was reached.

---

## 2. Structure of an Evidence Item

Each requirement evaluated generates an item containing:

```json
{
  "jobSkillName": "Spring Boot",
  "candidateSkillName": "springboot",
  "canonicalSkillName": "Spring Boot",
  "requirementType": "REQUIRED",
  "matchStatus": "MATCHED",
  "matchingMethod": "CONFIGURED_SYNONYM",
  "proficiencyComparison": "MEETS_REQUIREMENT",
  "experienceComparison": "EXCEEDS_REQUIREMENT",
  "confidenceScore": 0.95,
  "explanation": "Matched requirement 'Spring Boot' via configured synonym alias 'springboot' with status MATCHED."
}
```

---

## 3. Natural Language Explanation Templates

The `SkillMatchingEngine.generateExplanation()` method constructs precise, deterministic explanation sentences:

1. **Exact Match**:
   > *"Matched requirement '{req}' via exact term matching with status MATCHED."*
2. **Canonical / Synonym Match**:
   > *"Matched requirement '{req}' via configured synonym alias '{cand}' with status MATCHED."*
3. **Related Technology**:
   > *"Requirement '{req}' partially matched by related technology '{cand}'."*
4. **Missing Requirement**:
   > *"Candidate profile does not list required skill '{req}'."*
5. **Negative Match Protection**:
   > *"Negative match boundary enforced: Candidate skill '{cand}' does not satisfy requirement '{req}'."*

---

## 4. UI Evidence Audit List

In the Skill Match modal (`#srch-skill-match-modal`):
- `#srch-sm-evidence-list` renders every evaluation item as a distinct row.
- Each row displays:
  - Skill Name & Requirement Type (`REQUIRED` / `PREFERRED`)
  - Matching Method (`EXACT`, `CONFIGURED_SYNONYM`, `RELATED_SKILL`, `NONE`)
  - Left border color indicator (Green = Matched, Red = Missing, Orange = Partial)
  - Full natural language explanation text
