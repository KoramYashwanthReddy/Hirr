# HUSP Module 80: Personalization Transparency and Recruiter Control

## 1. Overview

Personalization in talent search (Module 71) tailors candidate rankings to an individual recruiter's historic preferences, preferred locations, target industries, and frequent hiring domains. However, unmonitored personalization risks creating "filter bubbles", introducing unintentional demographic bias, or confusing recruiters when identical searches yield different rankings for different team members.

Module 80 eliminates the black box of personalization by making all personalization adjustments completely transparent, quantifiable, and auditable.

---

## 2. Personalization Transparency Rules

1. **Explicit Indication**:
   The API and UI must state unambiguously whether personalization influenced the result:
   - `personalizationInfluenced: true` (with positive badge "Personalization Active")
   - `personalizationInfluenced: false` (with neutral badge "No Personalization Applied")

2. **Quantified Boost Display**:
   The exact numerical boost applied is displayed (e.g. `+5.0` or `+0.0`).

3. **Preference Factor Provenance**:
   The exact preferences that triggered the boost are listed:
   - *"Matched recruiter preferred location: San Francisco, CA (+5.0)"*
   - *"Matched recruiter preferred employment type: Full-time (+3.0)"*
   - *"Matched recruiter preferred skill: Kubernetes (+8.0)"*

4. **Non-Exclusion Guarantee**:
   The UI explicitly reassures recruiters that:
   > *"Personalization only re-ranks within permitted results based on your saved preferences. It never excludes candidates or alters tenant access."*

5. **Auditing & Control**:
   Recruiters can inspect their active search preferences at any time in Search Workspace (Module 75) or disable personalization per-query if an unskewed baseline ranking is needed.

