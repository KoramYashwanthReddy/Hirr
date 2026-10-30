# Module 27 — Requirement Configuration & Versioning Architecture

## 1. Overview
HirrApp enables recruiters and hiring managers to configure role-, department-, and company-specific verification requirements while providing guaranteed enterprise fallback defaults.

## 2. Requirement Categories
Requirements are classified using the `PreHireRequirementCategory` enumeration:
1. **`IDENTITY`**:
   - Government-issued photo identification (Passport, National ID, Driver's License).
   - Biometric or identity verification provider data.
2. **`EDUCATION`**:
   - Highest educational degree certificates and certified official transcripts.
3. **`EMPLOYMENT_HISTORY`**:
   - Relieving letters, service certificates, and background experience verifications from prior employers.
4. **`WORK_AUTHORIZATION`**:
   - Legal eligibility to work in the hiring jurisdiction (citizenship certificates, permanent resident cards, employment visas, work permits).
5. **`PROFESSIONAL_REFERENCE`**:
   - Formal references from former supervisors or senior colleagues. Often configured as non-mandatory or non-evidence-blocking.
6. **`EMPLOYER_DISCLOSURE`**:
   - Pre-onboarding policy acknowledgments, NDA/confidentiality agreements, intellectual property disclosures, and code of conduct attestations.

## 3. Dynamic Seeding of Enterprise Defaults
When a tenant creates a pre-hire verification workflow and has not yet defined custom templates, the system automatically provisions six canonical enterprise default requirements:
- `ID_GOVT_PHOTO`: Mandatory, Evidence Required.
- `DEGREE_VERIFICATION`: Mandatory, Evidence Required.
- `PRIOR_EMPLOYMENT_CHECK`: Mandatory, Evidence Required.
- `WORK_AUTH_VISA`: Mandatory, Evidence Required.
- `PROFESSIONAL_REFERENCE`: Optional, Non-blocking.
- `CONFIDENTIALITY_DISCLOSURE`: Mandatory, Evidence Required.

## 4. Immutability & Workflow Case Snapshotting
To prevent changes to templates from altering in-progress verifications:
- When a workflow is created, template attributes (`requirementKey`, `requirementName`, `category`, `description`, `isMandatory`, `evidenceRequired`) are copied directly into `PreHireVerificationCase`.
- Subsequent edits to global or company templates do not affect existing open or completed verification cases.

