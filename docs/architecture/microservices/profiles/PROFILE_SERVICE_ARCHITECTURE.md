# PROFILE SERVICE ARCHITECTURE SPECIFICATION

**Service Name:** `hyrrapp-profile-service`
**Port:** `8085` (`PROFILE_SERVICE_PORT`)
**Module:** 28 of 50
**Status:** Certified

---

## 1. Domain Boundary & Responsibilities

The Profile Service owns all candidate-facing and professional identity attributes:
- Candidate introductory information (names, headline, location, pronouns, bio).
- Work experiences and employment timelines.
- Educational qualifications and degrees.
- Technical skills, proficiencies, and verification statuses.
- Industry certifications and license credentials.
- Portfolio projects and repository URLs.
- Career preferences, target salaries, notice periods, and work modes.
- Profile completeness percentage and section progression metrics.
- Profile privacy flags and audit event logging.

---

## 2. Microservice Layer Architecture

```
[ Inbound Client / Gateway Traffic ]
           | (Bearer JWT)
           v
[ ProfileAuthenticationFilter ] -> Populates ProfilePrincipal in SecurityContext
           |
[ ProfileController ] (/api/profile/**, /api/v1/profile/**)
           |
[ ProfileService ] (Business Logic & Completeness Engine)
           |
[ Repositories ] (CandidateProfile, Experience, Education, Skill, Preferences)
           |
[ H2 / PostgreSQL Persistence ] (user_profiles, user_experiences, etc.)
```

### Internal S2S Architecture:
```
[ Upstream Services: Jobs, Applications, Recommendations ]
           | (X-Internal-Service-Key & X-Caller-Service)
           v
[ InternalProfileAuthFilter ] -> Verifies secret & allowlist
           |
[ InternalProfileController ] (/internal/v1/profile/**)
           |
[ ProfileService ] -> Read-only snapshots & candidate initialization
```\n