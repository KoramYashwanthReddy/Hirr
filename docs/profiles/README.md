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
| **01** | Complete Profiles Codebase Audit & Existing Functionality Analysis | [HIRRAPP_PROFILES_MODULE_01_AUDIT.md](HIRRAPP_PROFILES_MODULE_01_AUDIT.md)<br>[HIRRAPP_PROFILES_MODULE_01_INVENTORY.md](HIRRAPP_PROFILES_MODULE_01_INVENTORY.md)<br>[HIRRAPP_PROFILES_MODULE_01_UI_BASELINE.md](HIRRAPP_PROFILES_MODULE_01_UI_BASELINE.md) | Completed |
| **02** | Canonical Profile, Company Profile & Membership Data Architecture | [HIRRAPP_PROFILES_MODULE_02_CANONICAL_DATA_ARCHITECTURE.md](HIRRAPP_PROFILES_MODULE_02_CANONICAL_DATA_ARCHITECTURE.md) | Completed |
| **03** | Profiles Platform API Contracts & Validation Specifications | [HIRRAPP_PROFILES_MODULE_03_API_CONTRACTS.md](HIRRAPP_PROFILES_MODULE_03_API_CONTRACTS.md) | Completed |
| **04** | Complete Profiles Database Schema & Integrity Constraints | [HIRRAPP_PROFILES_MODULE_04_DATABASE_SCHEMA.md](HIRRAPP_PROFILES_MODULE_04_DATABASE_SCHEMA.md) | Completed |
| **05** | Canonical Personal Profile & Account Identity Management | [HIRRAPP_PROFILES_MODULE_05_PERSONAL_PROFILE_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_05_PERSONAL_PROFILE_IMPLEMENTATION.md) | Completed |
| **06** | Experience & Education Management | [HIRRAPP_PROFILES_MODULE_06_EXPERIENCE_EDUCATION_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_06_EXPERIENCE_EDUCATION_IMPLEMENTATION.md) | Completed |
| **07** | Skills, Projects, Certifications, Achievements & Portfolio | [HIRRAPP_PROFILES_MODULE_07_SKILLS_PROJECTS_CERTIFICATIONS_ACHIEVEMENTS_PORTFOLIO.md](HIRRAPP_PROFILES_MODULE_07_SKILLS_PROJECTS_CERTIFICATIONS_ACHIEVEMENTS_PORTFOLIO.md) | Completed |
| **08** | Resume, CV, Profile Documents & Secure File Management | [HIRRAPP_PROFILES_MODULE_08_RESUME_CV_DOCUMENTS_SECURE_FILE_MANAGEMENT.md](HIRRAPP_PROFILES_MODULE_08_RESUME_CV_DOCUMENTS_SECURE_FILE_MANAGEMENT.md) | Completed |
| **09** | Candidate Career Preferences, Job Preferences & Recruiter Availability | [HIRRAPP_PROFILES_MODULE_09_CAREER_JOB_PREFERENCES_RECRUITER_AVAILABILITY.md](HIRRAPP_PROFILES_MODULE_09_CAREER_JOB_PREFERENCES_RECRUITER_AVAILABILITY.md) | Completed |
| **10** | Canonical Company Profile & Organization Information Management | [HIRRAPP_PROFILES_MODULE_10_CANONICAL_COMPANY_PROFILE_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_10_CANONICAL_COMPANY_PROFILE_IMPLEMENTATION.md) | Completed |
| **11** | Company Branding, Logo, Cover Banner, Media & Social Links Management | [HIRRAPP_PROFILES_MODULE_11_COMPANY_BRANDING_MEDIA_SOCIAL_LINKS_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_11_COMPANY_BRANDING_MEDIA_SOCIAL_LINKS_IMPLEMENTATION.md) | Completed |
| **12** | Public Company Profile, Employer Branding and Company Careers Page | [HIRRAPP_PROFILES_MODULE_12_PUBLIC_COMPANY_PROFILE_CAREERS_PAGE_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_12_PUBLIC_COMPANY_PROFILE_CAREERS_PAGE_IMPLEMENTATION.md) | Completed |
| **13** | Company-Specific Member Work Profiles and Professional Identity | [HIRRAPP_PROFILES_MODULE_13_COMPANY_MEMBER_WORK_PROFILES_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_13_COMPANY_MEMBER_WORK_PROFILES_IMPLEMENTATION.md) | Completed |
| **14** | Company Membership Management, Active Context & Switcher | [HIRRAPP_PROFILES_MODULE_14_COMPANY_MEMBERSHIP_ACTIVE_CONTEXT_SWITCHER_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_14_COMPANY_MEMBERSHIP_ACTIVE_CONTEXT_SWITCHER_IMPLEMENTATION.md) | Completed |
| **15** | Personal Profile Visibility, Section-Level Privacy & Contact Privacy | [HIRRAPP_PROFILES_MODULE_15_PERSONAL_PROFILE_VISIBILITY_SECTION_PRIVACY_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_15_PERSONAL_PROFILE_VISIBILITY_SECTION_PRIVACY_IMPLEMENTATION.md) | Completed |
| **16** | Consent Management, Personal Data Access, Export, Correction, Deletion & Retention | [HIRRAPP_PROFILES_MODULE_16_CONSENT_DATA_ACCESS_EXPORT_DELETION_RETENTION_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_16_CONSENT_DATA_ACCESS_EXPORT_DELETION_RETENTION_IMPLEMENTATION.md) | Completed |
| **17** | Global and Company-Scoped Role-Based Access Control and Profile Authorization | [HIRRAPP_PROFILES_MODULE_17_RBAC_PROFILE_AUTHORIZATION_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_17_RBAC_PROFILE_AUTHORIZATION_IMPLEMENTATION.md) | Completed |
| **18** | Company Verification, Business Identity Governance and Ownership Controls | [HIRRAPP_PROFILES_MODULE_18_COMPANY_VERIFICATION_BUSINESS_IDENTITY_OWNERSHIP_CONTROLS_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_18_COMPANY_VERIFICATION_BUSINESS_IDENTITY_OWNERSHIP_CONTROLS_IMPLEMENTATION.md)<br>[HIRRAPP_PROFILES_MODULE_18_EXISTING_VERIFICATION_OWNERSHIP_AUDIT.md](HIRRAPP_PROFILES_MODULE_18_EXISTING_VERIFICATION_OWNERSHIP_AUDIT.md) | Completed |
| **19** | Profile Security, Sensitive Data Protection, Audit Logging and Privacy Enforcement | [HIRRAPP_PROFILES_MODULE_19_SECURITY_PRIVACY_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_19_SECURITY_PRIVACY_IMPLEMENTATION.md)<br>[HIRRAPP_PROFILES_MODULE_19_SECURITY_PRIVACY_AUDIT.md](HIRRAPP_PROFILES_MODULE_19_SECURITY_PRIVACY_AUDIT.md) | Completed |
| **20** | User/Candidate Profile Dashboard, Professional Profile and Profile Editor UI | [HIRRAPP_PROFILES_MODULE_20_CANDIDATE_PROFILE_DASHBOARD_EDITOR_IMPLEMENTATION.md](HIRRAPP_PROFILES_MODULE_20_CANDIDATE_PROFILE_DASHBOARD_EDITOR_IMPLEMENTATION.md)<br>[HIRRAPP_PROFILES_MODULE_20_CANDIDATE_PROFILE_UI_AUDIT.md](HIRRAPP_PROFILES_MODULE_20_CANDIDATE_PROFILE_UI_AUDIT.md) | Completed |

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
- [HIRRAPP_PROFILES_MODULES_02_28_IMPLEMENTATION_MAP.md](HIRRAPP_PROFILES_MODULES_02_28_IMPLEMENTATION_MAP.md)
- [HIRRAPP_PROFILES_MODULE_CODEBASE_AUDIT.md](HIRRAPP_PROFILES_MODULE_CODEBASE_AUDIT.md)
