# Cross-Domain JPA Refactor Disposition Matrix

## Systematic Classification of Discovered Relationships

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 16 of 50  
**Status:** Baseline Final  

---

| Finding ID | Entity & Field | Source Domain | Target Domain | Disposition | Rationale & Architectural Implementation |
|---|---|---|---|:---:|---|
| **REL-001** | `CompanyMember.user` | Company | IAM | **REFACTORED** | Added scalar `userId` and `getUserId()`. Preserved transitional entity getter for backward-compatible service lookups. |
| **REL-002** | `CompanyMember.company` | Company | SuperAdmin / Company | **REFACTORED** | Added scalar `companyId` and `getCompanyId()`. |
| **REL-003** | `CompanyMember.invitedBy` | Company | IAM | **REFACTORED** | Added scalar `invitedByUserId` and `getInvitedByUserId()`. |
| **REL-004** | `CompanyMember.removedBy` | Company | IAM | **REFACTORED** | Added scalar `removedByUserId` and `getRemovedByUserId()`. |
| **REL-005** | `CompanyMember.reportsTo` | Company | Company | **RETAINED** | Legitimate same-domain relationship within Company aggregate root. |
| **REL-014** | `UserProfile.user` | Profile | IAM | **REFACTORED** | Added scalar `userId` and `getUserId()`. Prepares profile database separation. |
| **REL-015** | `UserExperience.user` | Profile | IAM | **REFACTORED** | Added scalar `userId` and `getUserId()`. |
| **REL-016** | `UserSkill.user` | Profile | IAM | **REFACTORED** | Added scalar `userId` and `getUserId()`. |
| **REL-017** | `UserSkill.skill` | Profile | Profile | **RETAINED** | Legitimate same-domain relationship to Skill catalog. |
| **REL-018** | `UserEducation.user` | Profile | IAM | **REFACTORED** | Added scalar `userId` and `getUserId()`. |
| **REL-019** | `UserDocument.user` | Profile | IAM | **REFACTORED** | Added scalar `userId` and `getUserId()`. |
| **REL-026** | `JobApplication.interviews` | Application | Interview | **REFACTORED** | Completely removed `@OneToMany` cascade collection. Critical hazard eliminated. |
| **REL-027** | `JobApplication.evaluations` | Application | Application | **RETAINED** | Legitimate same-domain candidate evaluations collection. |
| **REL-028** | `JobApplication.statusHistory` | Application | Application | **RETAINED** | Legitimate same-domain application audit status history. |
| **REL-029** | `JobApplication.user` | Application | IAM | **REFACTORED** | Added scalar `userId` and `getUserId()`. |
| **REL-030** | `JobApplication.assignedRecruiter` | Application | IAM | **REFACTORED** | Already backed by scalar `assignedRecruiterId`. Transitional entity retained for display. |
| **REL-038** | `Interview.application` | Interview | Application | **REFACTORED** | Added scalar `applicationId` and `getApplicationId()`. Updated `InterviewMapper`. |
| **REL-039** | `Interview.participants` | Interview | Interview | **RETAINED** | Legitimate same-domain interview participant collection. |
| **REL-040** | `Interview.feedback` | Interview | Interview | **RETAINED** | Legitimate same-domain interview scorecard feedback collection. |
