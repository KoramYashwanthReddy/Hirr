# MODULE 07: DOMAIN AND ENTITY AUDIT

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 07 — People and Candidate Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This audit establishes the authoritative data models, downstream search projections, and boundary mechanisms governing people and candidate search in HirrApp. In accordance with HUSP architectural invariants, the search platform never acts as an authoritative source of truth. Authoritative data models remain in their respective primary domain services and PostgreSQL databases.

---

## 2. Authoritative Domain Entities vs. Search Projections

| Layer | Component / Location | Authoritative Entity / Projection | Ownership & Mutability |
| :--- | :--- | :--- | :--- |
| **Authoritative Core** | `com.hyrrapp.modules.user.entity` | `UserProfile` | Read/Write System of Record for candidate user identity, status, location, and headline. |
| **Authoritative Core** | `com.hyrrapp.modules.user.entity` | `UserProfilePrivacy` | Primary policy definition for profile visibility modes (`PUBLIC`, `CONNECTIONS_ONLY`, `RECRUITERS_ONLY`, `PRIVATE`). |
| **Authoritative Core** | `com.hyrrapp.modules.user.entity` | `UserSkill`, `UserExperience`, `UserEducation` | Normalised child tables containing professional credentials. |
| **Projection Layer** | `services/hyrrapp-search-service` | `CandidateSearchProjection` (`search_candidate_projections`) | Read-only downstream projection aggregated from authoritative user profile events. |
| **Search Engine Layer** | `services/hyrrapp-search-service` | `SearchDocumentEnvelope` / OpenSearch index `hirrapp_candidates_v1` | Derived, search-optimized inverted index with strict dynamic mapping and full-text analyzers. |

---

## 3. Candidate Field Audit

| Field Name | Authoritative Source | Downstream Representation | Index Status | Security / Privacy Classification |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `user_profiles.id` | `search_candidate_projections.id` | Indexed (`sourceId`) | Public identifier |
| `userId` | `user_profiles.user_id` | `search_candidate_projections.user_id` | Indexed (Attribute) | System identifier |
| `fullName` | `user_profiles.first_name` + `last_name` | `search_candidate_projections.full_name` | Indexed (`title`) | Display-safe professional name |
| `headline` | `user_profiles.headline` | `search_candidate_projections.headline` | Indexed (`snippet`, `attributes.headline`) | Public professional summary |
| `location` | `user_profiles.city`, `state`, `country` | `search_candidate_projections.location` | Indexed (`attributes.location`) | Coarse geographic region |
| `skills` | `user_skills.skill_name` | `search_candidate_projections.skills` | Indexed (`attributes.skills`, `skillsText`)| Normalized professional competencies |
| `experienceYears` | `user_experiences` calculation | `search_candidate_projections.experience_years` | Indexed (`attributes.experienceYears`) | Coarse numerical filter |
| `currentCompany` | `user_experiences` (current=true) | `search_candidate_projections.current_company` | Indexed (`attributes.currentCompany`)| Current employer |
| `avatarUrl` | `user_profiles.profile_photo_url` | `search_candidate_projections.avatar_url` | Display-only (`index: false`) | Public asset URL |
| `email` | `users.email` | Excluded from search projection | **PROHIBITED** | Personal Contact PII |
| `phoneNumber` | `users.phone_number` | Excluded from search projection | **PROHIBITED** | Personal Contact PII |
| `passwordHash` | `users.password` | Excluded from search projection | **PROHIBITED** | Authentication Credential |

---

## 4. Visibility & Access Classification Rules

Authoritative privacy settings in `UserProfilePrivacy` govern whether a candidate document is marked searchable:
1. `visibilityMode = PUBLIC` and `searchable = true` $\rightarrow$ `SearchVisibility.PUBLIC`. Candidate is retrievable in global and recruiter candidate searches.
2. `visibilityMode = PRIVATE` or `searchable = false` $\rightarrow$ `SearchVisibility.PRIVATE`. Candidate is filtered out of public search results.
3. Account Deactivated or Deleted $\rightarrow$ `SearchVisibility.DELETED`. Candidate record is purged or marked deleted.

---

## 5. Architectural Invariants Verified

* **Zero Source Modification**: Conversion and indexing adapters read projection data and never write to source database tables.
* **Non-destructive Indexing**: OpenSearch indexes are provisioned idempotently without dropping existing indices or destroying historic data.
* **Strict Minimization**: Prohibited fields (passwords, tokens, phone numbers, personal emails) are blocked at the mapper boundary and mapping schema.

