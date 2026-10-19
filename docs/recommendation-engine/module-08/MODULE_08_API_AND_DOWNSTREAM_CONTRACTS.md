# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 08: REST API & DOWNSTREAM SERVICE CONTRACTS

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 08 — Candidate & Recruiter Interest Profiling & Behavioral-Intent Modeling  
**Status:** COMPLETE (Production Ready & Verified)  
**Date:** October 2026  

---

## 1. REST Endpoints

Base Path: `/api/v1/recommendations/profile`

### 1.1 `GET /me`
Retrieves the effective interest profile for the authenticated caller.
* **Security:** Authenticated non-admin user (`USER`, `RECRUITER`, `HIRING_MANAGER`, etc.). Returns `403 Forbidden` for `ADMIN` or `SUPER_ADMIN`.
* **Response:** `ApiResponse<UserInterestProfileDto>`

```json
{
  "success": true,
  "message": "Operation completed successfully",
  "data": {
    "userId": 100,
    "primaryIntent": "ACTIVELY_JOB_SEEKING",
    "secondaryIntent": "SKILL_DEVELOPMENT",
    "intentConfidence": 88,
    "intentExplanation": "Active job search detected from recent applications, saved postings, and consistent job detail exploration.",
    "topSkills": [
      { "dimension": "SKILL", "key": "Java", "score": 90, "evidenceCount": 4 },
      { "dimension": "SKILL", "key": "Spring Boot", "score": 85, "evidenceCount": 3 }
    ],
    "topJobTitles": [
      { "dimension": "JOB_TITLE", "key": "Senior Backend Engineer", "score": 88, "evidenceCount": 3 }
    ],
    "profileVersion": 2,
    "lastCalculatedAt": "2026-10-17T02:40:00"
  }
}
```

### 1.2 `GET /intent`
Concise behavioral intent view for dashboard banners and personalization badges.
* **Response:** `ApiResponse<BehavioralIntentSummaryDto>`

```json
{
  "success": true,
  "data": {
    "userId": 100,
    "primaryIntent": "ACTIVELY_JOB_SEEKING",
    "confidence": 88,
    "explanation": "Active job search detected from recent applications, saved postings, and consistent job detail exploration.",
    "keySignals": [
      "Target titles: Senior Backend Engineer",
      "Key skills: Java, Spring Boot"
    ],
    "calculatedAt": "2026-10-17T02:40:00"
  }
}
```

### 1.3 `POST /refresh`
Explicitly forces recomputation of the user's interest profile and purges the Redis cache.
* **Response:** `ApiResponse<ProfileRebuildResponseDto>`

---

## 2. Downstream Java Service Contract

Downstream recommendation modules consume `RecommendationInterestSignalProvider`:

```java
public interface RecommendationInterestSignalProvider {
    Map<String, Integer> getSkillAffinities(Long userId);
    Map<String, Integer> getCategoryAffinities(Long userId);
    Set<String> getPreferredJobTitles(Long userId);
    Set<String> getPreferredLocations(Long userId);
    Set<String> getPreferredWorkModes(Long userId);
    BehavioralIntent getPrimaryIntent(Long userId);
    boolean isTargetSuppressed(Long userId, RecommendationCategory category, Long targetId);
}
```

### Downstream Consumer Mapping:
* **Module 09 (User Profile, Skills & Career Intelligence)**: Uses `getSkillAffinities()` and `getPrimaryIntent()`.
* **Module 11 (Personalized Job Recommendation Engine)**: Uses `getSkillAffinities()`, `getPreferredJobTitles()`, `getPreferredLocations()`, and `isTargetSuppressed()`.
* **Module 13 (Company Recommendation Engine)**: Uses `getCategoryAffinities()` and `isTargetSuppressed()`.
* **Module 14 (People & Recruiter Recommendation Engine)**: Uses `getPrimaryIntent()` and `getSkillAffinities()`.
* **Module 15 (Skill Gap & Learning Recommendation Engine)**: Uses `getSkillAffinities()` to compute missing skill sets.
