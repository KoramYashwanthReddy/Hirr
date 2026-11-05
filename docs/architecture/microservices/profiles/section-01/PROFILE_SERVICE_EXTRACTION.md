# MODULE 28 — PROFILE SERVICE EXTRACTION REPORT

**Project:** HirrApp
**Phase:** F — Identity & Profile Service Extraction
**Module:** 28 of 50
**Status:** PASS — Complete & Verified
**Service Extracted:** `services/hyrrapp-profile-service`
**Port:** `8085` (`PROFILE_SERVICE_PORT`)
**Date:** 2026-10-24

---

## 1. Executive Summary

Module 28 successfully extracts HirrApp's candidate profile management, professional work histories, educations, skills, certifications, projects, job preferences, and completion calculations from the monolith into an independently buildable, runnable, and testable microservice: `hyrrapp-profile-service`.

All profile domain capabilities have been isolated with clean data boundaries. Persistence relies strictly on scalar `userId` foreign references, eliminating any cross-service JPA relationships with the monolith or the newly extracted Identity Service. Single-writer authority over all profile tables (`user_profiles`, `user_experiences`, `user_educations`, `user_skills`, `user_certifications`, `user_projects`, `user_job_preferences`, and `profile_audit_events`) is firmly established.

---

## 2. Capability Inventory & Ownership Matrix

| Capability | Monolith Implementation (Pre-Module 28) | Extracted Profile Service Owner | Extraction Decision |
|:---|:---|:---|:---|
| Basic Profile & Bio | `com.hyrrapp.modules.user.entity.UserProfile` | `CandidateProfile` (`user_profiles`) | Extracted with single-writer authority |
| Work Experience | `com.hyrrapp.modules.user.entity.UserExperience` | `ProfileExperience` (`user_experiences`) | Extracted with scalar `userId` |
| Education History | `com.hyrrapp.modules.user.entity.UserEducation` | `ProfileEducation` (`user_educations`) | Extracted with scalar `userId` |
| Skills & Competencies | `com.hyrrapp.modules.user.entity.UserSkill` | `ProfileSkill` (`user_skills`) | Extracted with scalar `userId` |
| Certifications | `com.hyrrapp.modules.user.entity.UserCertification`| `ProfileCertification` (`user_certifications`) | Extracted with scalar `userId` |
| Projects & Portfolio | `com.hyrrapp.modules.user.entity.UserProject` | `ProfileProject` (`user_projects`) | Extracted with scalar `userId` |
| Job Preferences | `com.hyrrapp.modules.user.entity.UserJobPreference`| `ProfileJobPreference` (`user_job_preferences`)| Extracted with scalar `userId` |
| Profile Completeness | `ProfileCompletionService` (monolith) | `ProfileService.calculateCompletion` | Ported scoring engine (0-100%) |
| Profile Privacy | `UserProfile.publicVisibility` (monolith) | `CandidateProfile.publicVisibility` & guard | Strictly enforced cross-user isolation |
| Resume Binaries | S3 / MinIO via `UserDocument` | Retained in Storage domain; Profile references | Scalar document IDs referenced |
| User Credentials | Monolith `User.passwordHash` | `hyrrapp-identity-service` (Port 8084) | Preserved in Identity Service |

---

## 3. Technology Baseline & Architecture

- **Java Version:** 21 (LTS)
- **Framework:** Spring Boot 4.1.1, Spring Security, Spring Data JPA
- **Database:** PostgreSQL dialect (H2 in-memory for testing: `jdbc:h2:mem:profile_db`)
- **Port:** 8085 (`PROFILE_SERVICE_PORT`)
- **Security:** JWT Bearer token validation for client APIs, HMAC & caller allowlist for internal S2S calls
- **PostgreSQL Port 5432 Invariant:** Strictly verified and NOT accessed.\n