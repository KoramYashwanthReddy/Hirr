# HUSP Module 77 — Field-Aware Authorization and Privacy

## Canonical Field Mapping and Confidential Data Protection

### 1. The Security Mandate

In recruitment platforms, search indices frequently contain internal notes, confidential recruiter assessments, salary targets, and unredacted candidate contact details.
If a search query matches a word within a confidential recruiter feedback field (e.g. `query="difficult candidate"`), generating a snippet from that internal field would leak confidential data directly into the user interface.

**Mandatory Rule**: The highlighting subsystem must enforce strict field-level authorization allowlists and purge restricted fields before snippet generation.

---

### 2. Field Allowlists by Domain and Role

```mermaid
graph TD
    Request[Highlight Request Fields] --> Filter{Check Restricted Set}
    Filter -->|Restricted: internalNotes, confidentialFeedback, etc.| Drop[PURGE IMMEDIATELY]
    Filter -->|Not Restricted| RoleCheck{Caller Role}
    RoleCheck -->|Recruiter / Admin| RecruiterAllowlist[Permit Candidate & Job Fields]
    RoleCheck -->|General User / Candidate| PublicAllowlist[Permit Public Headline, Skills, Location]
    RecruiterAllowlist --> SnippetPipeline[Generate Contextual Snippets]
    PublicAllowlist --> SnippetPipeline
```

#### A. Candidate Domain Allowlists
- **Authorized Candidate Fields**: `headline`, `skills`, `summary`, `currentCompany`, `location`, `experienceYears`.
- **Public Candidate Fields**: `headline`, `skills`, `location`.
- **Restricted Fields (Never Highlighting / Never Displayed)**:
  - `internalRecruiterNotes`
  - `confidentialFeedback`
  - `restrictedSalaryDetails`
  - `candidatePrivateEmail`
  - `candidatePhone`

#### B. Job Domain Allowlists
- **Authorized Job Fields**: `title`, `company`, `location`, `skills`, `description`, `department`, `experienceLevel`.
- **Restricted Job Fields**:
  - `internalHiringManagerNotes`
  - `billingRates`
  - `confidentialBudget`

---

### 3. Implementation in `SearchHighlightServiceImpl`

Prior to running extraction or snippet generation on any item, `SearchHighlightServiceImpl` validates each key in the item's field map:
```java
if (RESTRICTED_FIELDS.contains(fieldName) || (!isRecruiter && !allowedFields.contains(fieldName))) {
    log.debug("Field [{}] omitted from search highlight evaluation due to authorization policy", fieldName);
    continue;
}
```
Field matches are tracked strictly under their authorized field key in `HighlightEvidenceDto.fieldMatches`. Unauthorized fields are never added to the evidence map or snippet list.

