# Module 28: Candidate, Recruiter & Interview Communication Management
## Offer & Pre-Hire Communication Integration

### 1. Integration Scope
Module 28 manages formal notifications across the offer generation, compensation approval, delivery, negotiation, pre-hire background verification, and hiring confirmation workflows built in Modules 25, 26, and 27.

---

### 2. Offer Communication Workflows

#### 2.1. Offer Delivery Notice (`OFFER_NOTIFICATION`)
- **Trigger**: When an authorized recruiter formally delivers a released job offer to the candidate.
- **Context Variables**: `candidateName`, `jobTitle`, `companyName`, `salary`, `currency`, `expiryDate`, `offerLink`.
- **Channels**: `BOTH` (In-App notification + formal email notice).
- **Compliance Policy**: Mandatory notice. Bypasses candidate notification opt-outs.

#### 2.2. Offer Expiration Reminder (`OFFER_REMINDER`)
- **Trigger**: Automated scheduled job 48 hours and 24 hours prior to offer expiration.
- **Context Variables**: `candidateName`, `jobTitle`, `companyName`, `expiryDate`.
- **Purpose**: Prevents unintended offer forfeiture due to missed deadlines.

#### 2.3. Offer Negotiation Notice (`OFFER_NEGOTIATION`)
- **Trigger**: Candidate submits requested revisions to compensation, title, or start date.
- **Recipients**: Recruiter and Hiring Manager.
- **Context**: Highlights proposed revisions and justification notes.

---

### 3. Pre-Hire Verification & Onboarding Workflows

#### 3.1. Verification Initiation (`PRE_HIRE_VERIFICATION`)
- **Trigger**: Triggered automatically upon candidate acceptance of job offer when pre-hire onboarding workflow begins.
- **Context Variables**: `candidateName`, `companyName`, `portalUrl`, `mandatoryRequirementsList`.
- **Candidate Action Required**: Prompts candidate to log in and upload mandatory verification evidence (degrees, identity proof, past employment records).

#### 3.2. Additional Evidence Request (`PRE_HIRE_ADDITIONAL_INFO`)
- **Trigger**: Recruiter flags an uploaded document as rejected or requests further clarification.
- **Context Variables**: `candidateName`, `companyName`, `requirementName`, `rejectionReason`, `dueDate`.
- **Action Required**: Candidate submits updated documentation directly in candidate pre-hire portal.

#### 3.3. Final Hiring Confirmation (`FINAL_HIRING_CONFIRMATION`)
- **Trigger**: Hiring authority confirms all pre-hire requirements are satisfied and issues final hiring sign-off.
- **Context Variables**: `candidateName`, `companyName`, `startDate`, `reportingManager`.
- **Outcome**: Marks candidate as officially `HIRED`, generates downstream payroll/HR handoff records, and welcomes candidate to the organization.

