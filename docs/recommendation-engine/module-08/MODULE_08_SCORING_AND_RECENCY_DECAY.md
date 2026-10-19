# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 08: DETERMINISTIC SCORING & RECENCY DECAY MODEL

**Platform:** HirrApp Enterprise Recruitment & Career Management Platform  
**Module:** 08 — Candidate & Recruiter Interest Profiling & Behavioral-Intent Modeling  
**Status:** COMPLETE (Production Ready & Verified)  
**Date:** October 2026  

---

## 1. Weight Matrix

The interest scoring model uses a deterministic, transparent weight matrix that differentiates explicit preference selection, genuine business conversions (applications, bookmarks), exploratory engagement (views, clicks), and negative feedback signals.

| Signal Type | Weight | Evidence Cap | Rationale |
| :--- | :---: | :---: | :--- |
| **Primary User Skill** | `+12.0` | 1 | Core self-attested technical capability |
| **Explicit User Preference** | `+10.0` | 1 | Configured job title, location, work mode |
| **Completed Job Application** (`JOB_APPLIED`) | `+10.0` | 20 | Highest behavioral intent signal |
| **Saved Job** (`JOB_SAVED`) | `+8.0` | 20 | Strong candidate consideration |
| **Company Follow** (`COMPANY_FOLLOWED`) | `+7.0` | 20 | Long-term organizational interest |
| **Positive Feedback** (`RECOMMENDATION_HELPFUL`) | `+6.0` | 20 | Explicit affirmation of relevance |
| **Skill Interaction** (`SKILL_RECOMMENDATION_CLICKED`)| `+4.0` | 20 | Upskilling exploration |
| **Career Growth Interaction** | `+4.0` | 20 | Promotion / advancement exploration |
| **People Interaction** (`PROFILE_VIEWED`) | `+4.0` | 20 | Professional networking |
| **Job Detail View / Click** | `+3.0` | 20 | General exploration |
| **Explicit Dismissal** (`JOB_DISMISSED`) | `-5.0` | 20 | Explicit negative signal |
| **Negative Feedback** (`NOT_RELEVANT`, `NOT_INTERESTED`) | `-7.0` | 20 | Strong topic rejection |
| **Unsaved / Unfollowed** | `-6.0` | 20 | Intent reversal |

---

## 2. Recency Decay Function

To ensure that recent candidate behavior reflects changing career directions without abruptly erasing established interests, time-based decay is applied to behavioral activities:

$$\text{DecayFactor}(t) = \begin{cases} 
1.00 & \text{if } \text{age} \le 7 \text{ days} \\
0.75 & \text{if } 8 \le \text{age} \le 30 \text{ days} \\
0.50 & \text{if } 31 \le \text{age} \le 90 \text{ days} \\
0.25 & \text{if } \text{age} > 90 \text{ days}
\end{cases}$$

### The Inactivity Rule
* **Explicit preferences NEVER decay**: User-selected job titles, work modes, and primary skills maintain a permanent $1.0$ decay multiplier regardless of user inactivity.
* Historical business actions remain in the audit/activity log for analytics and compliance according to retention policies.

---

## 3. Anti-Gaming Caps & Score Normalization

1. **Evidence Capping**: Max 20 interactions counted per single entity/key to prevent click-bombing or bot score inflation.
2. **Score Normalization**:
   $$\text{NormalizedScore} = \min(100, \max(0, \text{round}(\text{rawWeight} \times 3.5)))$$
3. **Negative Net Suppression**: Net scores $\le 0$ are suppressed and excluded from top candidate vectors.
