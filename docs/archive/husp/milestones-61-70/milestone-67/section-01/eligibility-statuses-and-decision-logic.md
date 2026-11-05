# Module 67: Eligibility Statuses and Deterministic Decision Logic

## 1. Status Definitions

The `EligibilityStatus` enum defines 5 distinct, deterministic outcomes:

```
[Start Evaluation]
        |
        v
Are any mandatory criteria failed? (Exp below min, Lower degree, Expired cert)
     /     \
   YES      NO
    |        |
    v        v
INELIGIBLE  Is mandatory information missing from candidate profile?
                 /     \
               YES      NO
                |        |
                v        v
INSUFFICIENT_INFORMATION Are any required credentials unverified?
                              /     \
                            YES      NO
                             |        |
                             v        v
                   POTENTIALLY_ELIGIBLE ELIGIBLE
```

---

## 2. Granular Status Semantics

1. **`ELIGIBLE`**:
   - All mandatory criteria (experience, educational level, certifications, employment type) are verified and met.
   - The candidate satisfies all baseline prerequisites for the role.
2. **`POTENTIALLY_ELIGIBLE`**:
   - The candidate appears to satisfy mandatory requirements, but certain credentials (such as professional certifications) are stated without third-party or documentary verification.
   - Triggers the `requiresManualReview = true` flag for human recruiters to review documentary evidence.
3. **`INELIGIBLE`**:
   - The candidate's verified record fails one or more mandatory requirements (e.g. 2 years experience against a 5-year requirement, or an expired certification).
4. **`INSUFFICIENT_INFORMATION`**:
   - The candidate profile omits mandatory sections (e.g. no employment history or no education records).
   - Missing fields are listed explicitly in `missingInformationFields`.
   - **Crucial Rule**: Missing information is never treated as positive proof that the candidate lacks the qualification; it simply indicates that criteria cannot be evaluated without additional data.
5. **`NOT_EVALUATED`**:
   - The job requisition has no eligibility rules or criteria configured.

