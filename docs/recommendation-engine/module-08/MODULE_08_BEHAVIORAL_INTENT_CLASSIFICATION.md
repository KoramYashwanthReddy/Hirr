# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 08: BEHAVIORAL INTENT CLASSIFICATION & PRIVACY SPECIFICATION

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 08 — Candidate & Recruiter Interest Profiling & Behavioral-Intent Modeling  
**Status:** COMPLETE (Production Ready & Verified)  
**Date:** October 2026  

---

## 1. Intent States & Decision Rules

Module 08 computes a primary and optional secondary intent from verified interactions:

| Behavioral Intent | Trigger Conditions | Default Confidence | Explanation |
| :--- | :--- | :---: | :--- |
| **`INSUFFICIENT_DATA`** | No preferences and 0 lifetime activities | 30% | Insufficient profile preferences and behavioral data; standard baseline recommendations will be provided. |
| **`LOW_RECENT_ACTIVITY`**| 0 activities in last 30d, but profile preferences or historical records exist | 50% | No interactions recorded within the last 30 days; recommendations are calibrated from explicit profile preferences. |
| **`ACTIVELY_JOB_SEEKING`**| $\ge 1$ applications OR $\ge 2$ saves OR ($\ge 5$ views with profile preferences) | 75% – 95% | Active job search detected from recent applications, saved postings, and consistent job detail exploration. |
| **`COMPANY_EXPLORATION`**| $\ge 2$ company follows/views AND company interactions $\ge 30\%$ of total 30d volume | 75% | Focused research on target organizations, employer brands, and corporate networks. |
| **`SKILL_DEVELOPMENT`** | $\ge 2$ skill recommendations clicked / learning interactions | 75% | Active engagement with skill gaps, technical proficiencies, and learning resources. |
| **`CAREER_GROWTH`** | $\ge 1$ career advancement / promotion pathways clicked | 70% | Interest in leadership pathways, career advancement trajectories, and promotional opportunities. |
| **`PROFESSIONAL_DISCOVERY`**| $\ge 2$ profile views or connection actions | 70% | Active networking and discovery of peers, alumni, and recruiting contacts. |
| **`EXPLORING_OPPORTUNITIES`**| General activity without concentration | 65% | Broad career exploration across multiple job families and industry tracks. |

---

## 2. Privacy & Compliance Guarantees

1. **Non-Inference of Protected Classes**:
   The engine does NOT infer, store, or score sensitive attributes (race, gender, sexual orientation, disability, medical status, religion, age, or political affiliation).
2. **Employment Decision Safeguard**:
   Behavioral intent is exclusively utilized as an informational ranking signal to display relevant feed items; it is never used to disqualify, reject, or autonomously evaluate candidates for employment requisitions.
3. **Transparency & User Inspection**:
   Users can inspect their effective interest profile and behavioral intent at any time via `/api/v1/recommendations/profile/me` and `/api/v1/recommendations/profile/intent`, and force a rebuild via `/refresh`.
