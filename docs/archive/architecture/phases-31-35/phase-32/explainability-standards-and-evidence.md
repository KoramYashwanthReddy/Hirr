# Module 32: Explainability Standards, Evidence Traceability & Score Auditing

## 1. Non-AI Explainability Foundation

HirrApp strictly forbids opaque or AI-generated explanations. Module 32 enforces rigorous explainability standards that require every recommendation explanation to be directly traceable to verified, reproducible input data and scoring policy rules.

### Core Governance Tenets
1. **Verifiable Traceability**: An explanation must directly reference verified candidate profile fields (explicit skills, work history, stated preferences) and job posting requirements.
2. **Zero Fabrication**: Explanations must never synthesize qualities, qualifications, or reasons that do not exist in canonical database records.
3. **Deterministic Reproducibility**: Under the same scoring policy version (e.g., `v1.0-deterministic`), identical inputs must yield identical sub-scores and explanation statements.
4. **Prerequisite Clarity**: Mandatory prerequisites (legal work authorization, mandatory certifications) are audited separately from soft weighted matching scores.

```mermaid
flowchart LR
    Candidate["Verified Candidate Profile<br/>(Skills, Experience, Preferences)"] --> Engine["Deterministic Scoring Engine<br/>(Policy: v1.0-deterministic)"]
    Job["Verified Job Posting<br/>(Required/Preferred Skills, Experience, Location)"] --> Engine
    Engine --> Output["DeterministicRelevanceScoreDto<br/>(Total: 0-100, Explanations, Match Lists)"]
    Output --> Audit["Module 32 Inspection<br/>(inspectExplanation API)"]
    Audit --> Verification{"Traceability Check<br/>100% Traceable to Evidence?"}
    Verification -->|PASS| Clean["SLA Compliant Snapshot"]
    Verification -->|FAIL| Finding["Governance Finding:<br/>EXPLANATION_INCOMPLETE"]
```

---

## 2. Explanation Evidence Taxonomy

Every recommendation score evaluated by Module 32 produces human-readable, evidence-backed components across 5 dimensions:

| Dimension | Weight | Explanation Example | Traceable Evidence Source |
| :--- | :---: | :--- | :--- |
| **Required Skills** | 40% | `Matched 2 of 3 required skills (66.7%)` | `CandidateSkill` vs `JobPosting.requiredSkills` |
| **Preferred Skills** | 20% | `Matched 1 of 2 preferred skills (50.0%)` | `CandidateSkill` vs `JobPosting.preferredSkills` |
| **Experience Range** | 20% | `Experience within target range (+0.5 yrs vs minimum 3.0 yrs)` | `UserExperience` sum vs `JobPosting.minExperienceYears` |
| **Location & Work Mode** | 10% | `Work mode preference (REMOTE) matches job specification` | `UserProfile.workMode` vs `JobPosting.workMode` |
| **Employment Type** | 10% | `Employment type (FULL_TIME) matches candidate preference` | `UserProfile.employmentType` vs `JobPosting.employmentType` |

---

## 3. Explanation Completeness SLA & Verification

Module 32 establishes a **95.0% Explanation Completeness SLA**. 

### Completeness Criteria
An evaluated recommendation is considered *Complete* if:
1. `scoringPolicyVersion` is present and valid (`v1.0-deterministic`).
2. `explanations` list is non-empty and contains entries for all active scoring dimensions.
3. Matched and missing required skills lists are explicitly populated.
4. Eligibility flag is explicitly evaluated (true/false) with associated prerequisite reason if ineligible.

### Inspection API Contract
```http
GET /api/v1/recommendations/governance/explanations/inspect?candidateId=10&jobId=20
Authorization: Bearer <token>
```
Response:
```json
{
  "success": true,
  "message": "Explanation evidence inspected successfully",
  "data": {
    "candidateId": 10,
    "jobId": 20,
    "scoringPolicyVersion": "v1.0-deterministic",
    "overallScore": 88.5,
    "eligible": true,
    "explanationComplete": true,
    "explanationCount": 2,
    "explanations": [
      "Matched 2 of 3 required skills (66.7%)",
      "Experience within range (+0.5 yrs)"
    ],
    "verifiedMatchedSkills": ["java", "spring boot"],
    "verifiedMissingSkills": ["kubernetes"],
    "experienceDeltaYears": 0.5,
    "missingDataNotice": "Candidate meets mandatory job prerequisites."
  }
}
```
If explanation completeness drops below 95.0%, Module 32 automatically creates a `HIGH` severity governance finding of type `EXPLANATION_INCOMPLETE`.

