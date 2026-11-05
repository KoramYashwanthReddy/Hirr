# HirrApp Profiles Platform Documentation Directory

This directory serves as the canonical home for all architecture, audit, design, and implementation documents for the **HirrApp Profiles Platform (Modules 01–28)**.

---

## Documentation Policy for Future Modules

To maintain repository cleanliness and organizational consistency:

1. **Mandatory Documentation Location:**
   - All implementation reports, audit documents, schema specifications, and technical guides for the Profiles Platform must be created inside this folder:
     `docs/profiles/`
   - **Do not create profile markdown documents in the root directory.**

2. **Standard File Naming Convention:**
   - Architecture & Implementation Reports:
     `HIRRAPP_PROFILES_MODULE_<XX>_<MODULE_NAME_UPPERCASE>.md`
     *(e.g., `HIRRAPP_PROFILES_MODULE_11_COMPANY_BRANDING_LOGO_BANNER_MEDIA_SOCIAL.md`)*
   - Audits, inventories, and maps:
     `HIRRAPP_PROFILES_<DESCRIPTOR>.md`

---

## Directory Index: Modules 01–20 (Completed)

| Module | Title | Documentation File | Status |
|:---:|:---|:---|:---:|
| **01** | Complete Profiles Codebase Audit & Existing Functionality Analysis | [PROFILES_AUDIT.md](PROFILES_AUDIT.md)<br>[PROFILES_INVENTORY.md](PROFILES_INVENTORY.md)<br>[PROFILES_UI_BASELINE.md](PROFILES_UI_BASELINE.md) | Completed |
| **02** | Canonical Profile, Company Profile & Membership Data Architecture | [PROFILES_CANONICAL_DATA_ARCHITECTURE.md](PROFILES_CANONICAL_DATA_ARCHITECTURE.md) | Completed |
| **03** | Profiles Platform API Contracts & Validation Specifications | [PROFILES_API_CONTRACTS.md](PROFILES_API_CONTRACTS.md) | Completed |
| **04** | Complete Profiles Database Schema & Integrity Constraints | [PROFILES_DATABASE_SCHEMA.md](PROFILES_DATABASE_SCHEMA.md) | Completed |
| **05** | Canonical Personal Profile & Account Identity Management | [PROFILES_PERSONAL_PROFILE_IMPLEMENTATION.md](PROFILES_PERSONAL_PROFILE_IMPLEMENTATION.md) | Completed |
| **06** | Experience & Education Management | [PROFILES_EXPERIENCE_EDUCATION_IMPLEMENTATION.md](PROFILES_EXPERIENCE_EDUCATION_IMPLEMENTATION.md) | Completed |
| **07** | Skills, Projects, Certifications, Achievements & Portfolio | [PROFILES_SKILLS_PROJECTS_CERTIFICATIONS_PORTFOLIO.md](PROFILES_SKILLS_PROJECTS_CERTIFICATIONS_PORTFOLIO.md) | Completed |
| **08** | Resume, CV, Profile Documents & Secure File Management | [PROFILES_RESUME_CV_DOCUMENTS_MANAGEMENT.md](PROFILES_RESUME_CV_DOCUMENTS_MANAGEMENT.md) | Completed |
| **09** | Candidate Career Preferences, Job Preferences & Recruiter Availability | [PROFILES_CAREER_PREFERENCES_AVAILABILITY.md](PROFILES_CAREER_PREFERENCES_AVAILABILITY.md) | Completed |
| **10** | Canonical Company Profile & Organization Information Management | [PROFILES_CANONICAL_COMPANY_PROFILE.md](PROFILES_CANONICAL_COMPANY_PROFILE.md) | Completed |
| **11** | Company Branding, Logo, Cover Banner, Media & Social Links Management | [PROFILES_COMPANY_BRANDING_MEDIA_LINKS.md](PROFILES_COMPANY_BRANDING_MEDIA_LINKS.md) | Completed |
| **12** | Public Company Profile, Employer Branding and Company Careers Page | [PROFILES_PUBLIC_COMPANY_CAREERS_PAGE.md](PROFILES_PUBLIC_COMPANY_CAREERS_PAGE.md) | Completed |
| **13** | Company-Specific Member Work Profiles and Professional Identity | [PROFILES_COMPANY_MEMBER_WORK_PROFILES.md](PROFILES_COMPANY_MEMBER_WORK_PROFILES.md) | Completed |
| **14** | Company Membership Management, Active Context & Switcher | [PROFILES_COMPANY_MEMBERSHIP_CONTEXT_SWITCHER.md](PROFILES_COMPANY_MEMBERSHIP_CONTEXT_SWITCHER.md) | Completed |
| **15** | Personal Profile Visibility, Section-Level Privacy & Contact Privacy | [PROFILES_PERSONAL_VISIBILITY_PRIVACY.md](PROFILES_PERSONAL_VISIBILITY_PRIVACY.md) | Completed |
| **16** | Consent Management, Personal Data Access, Export, Correction, Deletion & Retention | [PROFILES_CONSENT_EXPORT_DELETION_RETENTION.md](PROFILES_CONSENT_EXPORT_DELETION_RETENTION.md) | Completed |
| **17** | Global and Company-Scoped Role-Based Access Control and Profile Authorization | [PROFILES_RBAC_AUTHORIZATION.md](PROFILES_RBAC_AUTHORIZATION.md) | Completed |
| **18** | Company Verification, Business Identity Governance and Ownership Controls | [PROFILES_COMPANY_VERIFICATION_IDENTITY_CONTROLS.md](PROFILES_COMPANY_VERIFICATION_IDENTITY_CONTROLS.md)<br>[PROFILES_VERIFICATION_OWNERSHIP_AUDIT.md](PROFILES_VERIFICATION_OWNERSHIP_AUDIT.md) | Completed |
| **19** | Profile Security, Sensitive Data Protection, Audit Logging and Privacy Enforcement | [PROFILES_SECURITY_PRIVACY_IMPLEMENTATION.md](PROFILES_SECURITY_PRIVACY_IMPLEMENTATION.md)<br>[PROFILES_SECURITY_PRIVACY_AUDIT.md](PROFILES_SECURITY_PRIVACY_AUDIT.md) | Completed |
| **20** | User/Candidate Profile Dashboard, Professional Profile and Profile Editor UI | [PROFILES_CANDIDATE_DASHBOARD_EDITOR.md](PROFILES_CANDIDATE_DASHBOARD_EDITOR.md)<br>[PROFILES_CANDIDATE_UI_AUDIT.md](PROFILES_CANDIDATE_UI_AUDIT.md) | Completed |

---

## Roadmap: Upcoming Modules (Modules 21–28)

Future implementation reports must be placed in `docs/profiles/`:
- **Module 21:** Candidate Portfolio & Rich Showcase Project Media
- **Module 22:** Professional Recommendations, Endorsements & Peer Testimonials
- **Module 23:** Multi-Profile Switcher, Personal-to-Company Transition & RBAC
- **Module 24:** Profiles Platform Notifications, Activity Feeds & Digest Delivery
- **Module 25:** Profiles Data Export, PDF Resume Generation & GDPR Data Takeout
- **Module 26:** Candidate Matching & Recruiter Search Profiling Engine
- **Module 27:** Profiles Security Hardening, Audit Trail & Tamper Prevention
- **Module 28:** Production Acceptance, Enterprise Compliance & Final Signoff

---

## Master Architecture Map
- [PROFILES_IMPLEMENTATION_MAP.md](PROFILES_IMPLEMENTATION_MAP.md)
- [PROFILES_CODEBASE_AUDIT.md](PROFILES_CODEBASE_AUDIT.md)
