# MODULE 10 REPOSITORY AUDIT REPORT: ENTERPRISE SKILL TAXONOMY, CANONICALIZATION & MATCHING

**Date:** 2026-11-06  
**Auditor:** Principal Software Architect, Senior Java 21 & Spring Boot Engineer, Taxonomy Specialist  
**Application:** HirrApp (Modular Monolith)  
**Target Module:** Module 10 — Enterprise Skill Taxonomy, Canonicalization & Matching  

---

## 1. Audit Scope & Objectives

The purpose of this audit is to evaluate the existing codebase for:
1. Existing skill entities, taxonomies, aliases, and repositories.
2. Candidate profile skill structures and constraints.
3. Job posting requirement representations and existing matching engines.
4. Resume Intelligence module integrations (Modules 01–09).
5. Database schemas, indexes, and migrations.
6. REST API conventions and authorization models.
7. Frontend architecture and file organization rules.
8. Gaps to be implemented strictly within Module 10 boundaries without pre-implementing Modules 11–25.

---

## 2. Existing Component Inventory & Reusability Assessment

### 2.1 Skill Entities & Taxonomy Persistence
| Component | Location | Status | Action in Module 10 |
|---|---|---|---|
| `Skill` entity | `com.hyrrapp.modules.user.entity.Skill` | Fully implemented (`skills` table: id, name, category, search_key, is_active, description, category_id, created_at) | **Reuse as canonical skill entity**. Extend with `parent_skill_id`, `is_deprecated`, `updated_at`. |
| `SkillAlias` entity | `com.hyrrapp.modules.jobs.taxonomy.entity.SkillAlias` | Fully implemented (`skill_aliases` table: id, skill_id, alias, normalized_alias, created_at) | **Reuse as canonical alias entity**. Extend with `is_active`. |
| `SkillRepository` | `com.hyrrapp.modules.user.repository.SkillRepository` | Fully implemented (`findByNameIgnoreCase`, `findBySearchKey`, `searchByName`, `searchActiveSkills`, `findByCategoryIdAndIsActiveTrueOrderByNameAsc`) | **Reuse and extend** with taxonomy search and pagination methods. |
| `SkillAliasRepository` | `com.hyrrapp.modules.jobs.taxonomy.repository.SkillAliasRepository` | Fully implemented (`findByNormalizedAlias`, `existsByNormalizedAlias`, `findBySkillId`, `searchAliases`) | **Reuse**. |
| `JobCategoryEntity` | `com.hyrrapp.modules.jobs.taxonomy.entity.JobCategoryEntity` | Fully implemented (`job_categories` table: id, name, slug, description, parent_id, is_active, display_order) | **Reuse for hierarchical categorization**. |
| `JobCategoryRepository` | `com.hyrrapp.modules.jobs.taxonomy.repository.JobCategoryRepository` | Fully implemented with cycle detection and hierarchy traversal | **Reuse**. |
| `CanonicalSkillDictionary` | `com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary` | High-quality curated in-memory catalog of canonical skills, categories, synonyms, and complementary skills | **Leverage as high-confidence seed and reference dictionary**. |
| `UserSkill` | `com.hyrrapp.modules.user.entity.UserSkill` | Candidate profile skills (`user_skills` table: user_id, skill_id, is_primary, proficiency_level, years_of_experience, verified_status) | **Preserve untouched**. (Module 16 owns profile auto-enrichment). |

### 2.2 Existing Services & Controllers
| Service / Controller | Location | Responsibility | Module 10 Decision |
|---|---|---|---|
| `JobTaxonomyService` | `com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService` | Manages categories, skills, and aliases | **Reuse & extend** for admin taxonomy management. |
| `AdminTaxonomyController` | `com.hyrrapp.modules.jobs.taxonomy.controller.AdminTaxonomyController` | Superadmin REST controller (`/api/super-admin/taxonomy`) | **Reuse & extend** with alias conflict checks, deprecation, and review items. |
| `ReferenceDataController` | `com.hyrrapp.modules.jobs.taxonomy.controller.ReferenceDataController` | Public/authenticated reference data (`/api/v1/reference-data/skills/...`) | **Reuse** for candidate/client taxonomy lookups. |
| `CandidateJobMatchingServiceImpl` | `com.hyrrapp.modules.recommendation.service.impl.CandidateJobMatchingServiceImpl` | Production candidate-to-job matching engine across 7 dimensions | **Do NOT replace or duplicate**. Module 10 provides canonical taxonomy compatibility; Module 18 owns complete alignment. |
| `CandidateResumeController` | `com.hyrrapp.modules.candidate.controller.CandidateResumeController` | Primary candidate resume API (`/api/v1/candidates/me/resumes/{id}/...`) | **Extend** with `/skills` and `/canonicalize-skills` endpoints. |

### 2.3 Upstream Resume Intelligence Pipeline Integration
| Upstream Module | Artifact / Interface | Integration Method in Module 10 |
|---|---|---|
| Module 04 | `ResumeVersionDomainAndPersistence` | Lineage tracking; version-specific persistence; synchronization with `resume_parsing_results`. |
| Module 05 | `ResumeLayoutAdaptationService` | Source of clean linearized and column-adapted text (`adapted_text`). |
| Module 06 | `ResumeSectionRecognitionService` | Extracts explicit `SectionType.SKILLS` sections. |
| Module 09 | `ResumeQualificationsExtractionService` | Ingests uncanonicalized technologies from `ExtractedProjectRecord.technologies`. |

---

## 3. Gap Analysis: What Must Be Built

1. **Database Schema Enhancements**:
   - `resume_skill_canonicalizations`: New table linking `resume_versions`, `user_documents`, and `users`, storing canonicalized skills JSON, ambiguous skills JSON, unrecognized skills JSON, status, and metrics.
   - `skill_review_items`: New table tracking unrecognized terms and ambiguous matches for administrative triage.
   - `skills` table additions: `parent_skill_id`, `is_deprecated`, `updated_at`.
   - `skill_aliases` table additions: `is_active`.
2. **Domain Models & DTOs**:
   - Match enums: `SkillMatchMethod` (`EXACT_CANONICAL`, `EXACT_ALIAS`, `NORMALIZED_RULE`, `AMBIGUOUS`, `UNRECOGNIZED`), `SkillMatchStatus` (`CONFIRMED`, `PROVISIONAL`, `AMBIGUOUS`, `UNRECOGNIZED`), `CanonicalizationStatus` (`NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`, `COMPLETED_WITH_WARNINGS`, `FAILED`).
   - Models & DTOs: `CanonicalSkillMatch`, `AmbiguousSkillMatch`, `UnrecognizedSkillTerm`, `ResumeSkillCanonicalizationProfile`, and DTO equivalents.
3. **Deterministic Canonicalization Engine**:
   - `ResumeSkillCanonicalizationEngine` & implementation:
     - Exact canonical-name matching.
     - Exact alias matching.
     - Punctuation-aware normalization (preserving `+`, `#`, `.`, `/`).
     - Distinguishing near-homonyms (`Java` vs `JavaScript`, `C` vs `C++` vs `C#`, `SQL` vs `PostgreSQL`, `React` vs `React Native`, `Spring` vs `Spring Boot`, `.NET` vs `.NET Framework`).
     - Disambiguation and conflict detection.
     - Extraction from explicit skills sections and Module 09 project technologies.
     - Zero AI / Zero LLM / Zero SSRF.
4. **Service & Versioning Layer**:
   - `ResumeSkillCanonicalizationService`: Orchestrates extraction, canonicalization, persistence, security verification, and version audit synchronization.
   - `ResumeVersionDto` & `ResumeVersionServiceImpl`: Enrich version history with `skillsStatus` and `canonicalSkillsCount`.
5. **REST API Extensions**:
   - Candidate endpoints:
     - `GET /api/v1/candidates/me/resumes/{id}/skills`
     - `GET /api/v1/candidates/me/resumes/{id}/versions/{versionNumber}/skills`
     - `POST /api/v1/candidates/me/resumes/{id}/canonicalize-skills`
   - Superadmin taxonomy endpoints:
     - `GET /api/super-admin/taxonomy/skills` (paginated, filtered by category and status)
     - `POST /api/super-admin/taxonomy/skills/{id}/aliases`
     - `DELETE /api/super-admin/taxonomy/skills/{id}/aliases/{aliasId}`
     - `PATCH /api/super-admin/taxonomy/skills/{id}/deprecate`
     - `GET /api/super-admin/taxonomy/review-items`
     - `POST /api/super-admin/taxonomy/review-items/{id}/resolve`
     - `POST /api/super-admin/taxonomy/review-items/{id}/reject`
6. **Frontend UI (Strict 4-File Feature Directory Rule)**:
   - Superadmin Skill Taxonomy Console: `frontend/app/admin/skill-taxonomy/`
     - `skill-taxonomy.html`
     - `skill-taxonomy.css`
     - `skill-taxonomy.js`
     - `skill-taxonomy.api.js`
   - Candidate Resume Skills View: Extend `frontend/app/user/resume-upload/` (`resume-upload.html`, `resume-upload.css`, `resume-upload.js`, `resume-upload.api.js`) with Skills tab (`#ru-tab-skills` / `#ru-skills-box`) displaying canonicalized skills, match methods, categories, and review statuses.

---

## 4. Architectural Guardrails & Constraints

1. **Zero-AI / Zero-LLM**: 100% deterministic regex, dictionary, and database-driven matching.
2. **Zero-SSRF**: No outbound HTTP requests or URL resolutions.
3. **Candidate Profile Isolation**: Do not overwrite confirmed `UserSkill` records (Module 16 owns profile auto-enrichment).
4. **Job Matching Boundary**: Do not create a competing matching engine (Module 18 owns resume-to-job requirement alignment and match scoring).
5. **No Premature Implementation**: Strictly scoped to Module 10. Do not implement Modules 11–25.

