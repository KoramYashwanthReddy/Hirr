# HUSP Module 80: Evidence Extraction and Provenance

## 1. Overview

A critical requirement of Module 80 is that ranking explanations must be **evidence-based**. An explanation that asserts "matches candidate experience" without showing the matching candidate record or query token is unacceptable in enterprise compliance.

---

## 2. Provenance Model

Every factor contribution is backed by an explicit provenance link:
```json
{
  "category": "QUERY_RELEVANCE",
  "factorName": "Name Query Match",
  "direction": "POSITIVE",
  "numericalContribution": 0.14,
  "configuredWeight": "+0.14",
  "description": "Candidate name matches query terms",
  "evidenceText": "\"Sarah Jenkins\" matches query \"Sarah\""
}
```

### Evidence Extraction Rules:
1. **Direct Field Matching**:
   When a factor matches a specific field (e.g., `fullName`, `headline`, `location`, `skills`), the exact value from the canonical entity record is extracted.
2. **Quoted Term Provenance**:
   The evidence text explicitly quotes both the query term and the matching document attribute.
3. **No Inference of Phantom Evidence**:
   If a candidate matched on fuzzy synonym expansion (e.g. `K8s` -> `Kubernetes`), the provenance notes the explicit vocabulary mapping rather than pretending it was an exact literal match.
4. **Data Privacy Preservation**:
   Evidence text extracts only authorized, public or recruiter-permitted candidate fields. Confidential fields (e.g. personal email, phone number, salary expectations) are never included in evidence snippets.

