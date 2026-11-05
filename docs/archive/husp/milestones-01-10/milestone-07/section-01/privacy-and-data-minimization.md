# MODULE 07: PRIVACY AND DATA MINIMIZATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 07 — People and Candidate Search Index  
**Date**: November 2026  

---

## 1. Data Minimization Principles

The candidate search index stores derived professional representations intended for talent discovery, recruiter sourcing, and applicant matching. It is explicitly designed **not** to replicate complete user accounts or sensitive personal records.

---

## 2. Prohibited Fields Verification

The following classes of sensitive attributes are strictly barred from the candidate index:

1. **Authentication Secrets**: Passwords, BCrypt/PBKDF2 hashes, salt, authentication tokens, JWTs, refresh tokens, API keys, session cookies.
2. **Direct Contact PII**: Personal email addresses, personal telephone numbers, WhatsApp IDs, residential street addresses, postal codes.
3. **National / Legal Identifiers**: Social Security Numbers (SSN), Aadhaar numbers, National Identity cards, passport numbers, driving licenses, tax identifiers.
4. **Demographic / Special Category Data**: Date of birth, precise age, marital status, religion, caste, political affiliations, medical/health data.
5. **Private Recruitment Feedback**: Interview scorecards, recruiter feedback notes, candidate salary history, internal rejection reasons.

---

## 3. Defense-in-Depth Enforcement Layers

Minimization invariants are enforced across three redundant architectural layers:

1. **Mapper Boundary**: `CandidateSearchDocumentMapper` reads exclusively from the projection and explicitly constructs the attribute map. It never performs reflection or automatic entity-to-document serialization.
2. **Validator Boundary**: `CandidateIndexMappingValidator` iterates over the generated attribute keys and inspects the JSON mapping against a prohibited field registry (`password`, `token`, `secret`, `email`, `phone`, `ssn`, `dob`, etc.), throwing a `SecurityException` upon any violation.
3. **OpenSearch Schema Boundary**: The index mapping specifies `"dynamic": "strict"` at both the root level and the `attributes` level. Any unmapped field passed to OpenSearch is rejected at the transport layer by the search cluster.

