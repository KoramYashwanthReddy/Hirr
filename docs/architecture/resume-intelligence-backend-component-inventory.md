# HirrApp Enterprise Resume Intelligence & Profile Enrichment
## Backend Component Inventory — Module 01

**Document ID:** COMP-INV-BACKEND-001  
**Status:** EVIDENCE-BACKED INVENTORY  
**Date:** 2026-11-05  

---

### Component Inventory Table

| ID | Component Name | Category | Status | File Path | Responsibilities & Public Interfaces | Required Integration Action |
|:---|:---|:---|:---|:---|:---|:---|
| **CAP-01** | `CandidateResumeServiceImpl` | Ingestion & Storage | `VERIFIED_EXISTING` | `src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java` | Handles multipart resume upload, 10MB limits, magic bytes, filesystem persistence, outbox event emission (`uploadResume`, `downloadResume`). | Reuse as primary ingestion boundary; extend in Module 02 to check parsing eligibility. |
| **CAP-02** | `DocumentTextExtractor` | Text Extraction | `MISSING` | Target: `src/main/java/com/hyrrapp/modules/resumeintelligence/extractor/DocumentTextExtractor.java` | Plain text and layout extraction from PDF and DOCX documents with memory limiters. | Implement in Module 03 after adding Apache Tika dependencies to root `pom.xml`. |
| **CAP-03** | `ResumeSectionSegmenter` | Section Recognition | `MISSING` | Target: `src/main/java/com/hyrrapp/modules/resumeintelligence/fsm/ResumeSectionSegmenter.java` | Finite-State Machine segmenting text into Contact, Summary, Experience, Education, Skills, and Projects. | Implement deterministic regex FSM in Module 06. |
| **CAP-04** | `CanonicalSkillDictionary` | Skill Taxonomy | `PARTIALLY_IMPLEMENTED` | `src/main/java/com/hyrrapp/modules/search/suggestion/CanonicalSkillDictionary.java` | In-memory taxonomy with 50+ canonical skills, synonyms, categories, and complementary graphs (`findByNameOrSynonym`, `findMatches`). | Module 10 will wrap with Aho-Corasick automaton enforcing regex word boundaries (`\b`). |
| **CAP-05** | Candidate Profile JPA Entities | Profile Domain | `VERIFIED_EXISTING` | `src/main/java/com/hyrrapp/modules/user/entity/UserProfile.java` | `UserProfile`, `UserExperience`, `UserEducation`, `UserSkill`, `UserCertification`. | Target entities for Module 16 auto-enrichment; add extraction provenance flags in Module 16. |
| **CAP-06** | `CandidateJobMatchingServiceImpl` | Matching Engine | `VERIFIED_EXISTING` | `src/main/java/com/hyrrapp/modules/recommendation/service/impl/CandidateJobMatchingServiceImpl.java` | 7-dimension deterministic weighted compatibility engine (Skills 35%, Experience 15%, Role 10%, etc.). | Immediate consumer of auto-enriched candidate profiles in Module 18; requires no core algorithm changes. |
| **CAP-07** | `TransactionalOutboxService` & Publisher | Async Pipeline | `PARTIALLY_IMPLEMENTED` | `src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java` | Atomic event recording and scheduled leased background dispatch (`publish`, `claimPendingBatch`). | Register `ResumeParsingEventListener` in Module 14 to consume `candidate.resume.uploaded`. |
| **CAP-08** | `EntitlementService` | Billing & Quotas | `PARTIALLY_IMPLEMENTED` | `src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java` | Enforces plan limits on job postings and resume exports (`canPostJob`, `canExportResume`). | Add `canParseResume(userId)` and `recordResumeParseUsage(userId)` in Module 17. |
| **CAP-09** | `ResumeExtractionStagingRepository` | Staging & Review | `MISSING` | Target: `candidate_resume_extractions` table in `schema.sql` | Staging table for candidates to inspect, edit, and approve extracted data before profile mutation. | Add database migration `V147_1__resume_parsing_intelligence.sql` in Module 04. |
| **CAP-10** | `ResumeExperienceCalculator` | Timeline Intelligence | `PARTIALLY_IMPLEMENTED` | `src/main/java/com/hyrrapp/modules/recommendation/service/impl/TalentPoolRecommendationServiceImpl.java:934` | Calculates career duration and tenure across employment records. | Implement `DateIntervalMerger` in Module 11 to coalesce overlapping `YearMonth` intervals. |

