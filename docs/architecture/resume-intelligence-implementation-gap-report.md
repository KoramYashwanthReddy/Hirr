# HirrApp Enterprise Resume Intelligence & Profile Enrichment
## Implementation Gap Report — Module 01

**Document ID:** GAP-REPORT-001  
**Status:** EVIDENCE-BACKED GAPS & MITIGATIONS  
**Date:** 2026-11-05  

---

### Executive Gap Summary

The architecture audit conducted in Module 01 verified that while HirrApp possesses an enterprise-grade candidate profile domain, canonical skill dictionary, and 7-dimension matching engine, seven technical gaps must be resolved across Modules 02–17.

---

### Gap Matrix & Remediation Plan

| Gap ID | Description | Severity | Affected Module | Evidence from Codebase | Remediation Plan |
|:---|:---|:---:|:---:|:---|:---|
| **GAP-01** | **Total Absence of Document Text Extraction Libraries** | `CRITICAL` | Module 03 | Root `pom.xml` contains no Apache Tika, PDFBox, or POI dependencies. Uploaded files remain unparsed binary streams. | Add `org.apache.tika:tika-core:2.9.2` and `tika-parsers-standard-package:2.9.2` in Module 03. |
| **GAP-02** | **Disconnected Transactional Outbox Consumer** | `HIGH` | Module 14 | `CandidateResumeServiceImpl.java` emits `candidate.resume.uploaded` to `outbox_events`, but zero consumers subscribe to it. | Implement `ResumeParsingEventListener` in Module 14 subscribing to domain events. |
| **GAP-03** | **Missing Quota Metering & Plan Tier Discrepancy** | `HIGH` | Module 17 | `EntitlementService.java` has no `canParseResume()`. `matrix.md` lists 4 tiers, while `schema.sql` defines 3 commercial tiers (`FREE`, `PREMIUM`, `PRO`). | Align product with authoritative `schema.sql` and add `canParseResume(userId)` in Module 17. |
| **GAP-04** | **Flawed Experience Duration Calculations** | `MEDIUM` | Module 11 | `TalentPoolRecommendationServiceImpl.java:934` calculates `endYear - startYear`, double-counting overlapping tenures and ignoring months. | Implement `DateIntervalMerger` in Module 11 using `YearMonth` intervals to coalesce overlapping ranges. |
| **GAP-05** | **Substring Skill Matching False Positives** | `MEDIUM` | Module 10 | `CanonicalSkillDictionary.java:148` uses string `contains()`, matching short tokens (e.g., "go") inside arbitrary words ("algorithms"). | Wrap dictionary in Module 10 with an Aho-Corasick automaton enforcing regex word boundaries (`\b`). |
| **GAP-06** | **Intermediate Review Staging Schema Absent** | `HIGH` | Module 04 | PostgreSQL schema has no staging table or review status columns for candidate inspection before profile modification. | Add migration `V147_1__resume_parsing_intelligence.sql` in Module 04. |
| **GAP-07** | **Profile Provenance Metadata Absent** | `MEDIUM` | Module 16 | `UserExperience` and `UserSkill` do not track whether a record was manually typed or auto-extracted from resume ID `X`. | Introduce extraction provenance flags and audit history logging in Module 16. |

