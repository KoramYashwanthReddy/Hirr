# HirrApp Unified Search Platform (HUSP) — Module 44
## Search Data Minimization & Attribute Boundary Review

### 1. Principle of Data Minimization in Search Systems
Under GDPR Article 5(1)(c) and enterprise privacy standards, personal data collected and indexed for search must be adequate, relevant, and limited to what is strictly necessary in relation to the purposes for which they are processed.

Search indices (OpenSearch, local projection tables, multi-tier caches) represent derived read models optimized for discovery, filtering, and relevance ranking. They must **never** duplicate full relational entity graphs, confidential evaluations, or unneeded personal identifiers.

---

### 2. Comprehensive Search Projection & Index Schema Audit

```
+----------------------------------------------------------------------------------------------------------------+
|                                    SEARCH ENTITY ATTRIBUTE MINIMIZATION MATRIX                                 |
+----------------------------------------------------------------------------------------------------------------+
| ENTITY DOMAIN | ALLOWED SEARCH ATTRIBUTES                        | STRICTLY PROHIBITED ATTRIBUTES              |
+---------------+--------------------------------------------------+---------------------------------------------+
| CANDIDATE     | id, userId, fullName, headline, location, skills,| email, phone, physicalAddress, ssn,         |
|               | experienceYears, currentCompany, avatarUrl,      | dateOfBirth, gender, race, nationality,     |
|               | publicProfile, searchable, updatedAt             | salaryCurrent, salaryExpectation, notes,    |
|               |                                                  | interviewScores, backgroundChecks, resumePdf|
+---------------+--------------------------------------------------+---------------------------------------------+
| JOB           | id, title, companyName, companyId, location,     | internalRecruiterNotes, billingRate,        |
|               | workMode, employmentType, experienceLevel,       | maxBudgetCap, candidateEvaluationFormId,    |
|               | department, skills, salaryMin, salaryMax,        | internalAgencyMargins, hiringBudgetCode     |
|               | currency, description, status, postedAt,         |                                             |
|               | easyApply, applicantCount                        |                                             |
+---------------+--------------------------------------------------+---------------------------------------------+
| COMPANY       | id, name, industry, location, description,       | bankDetails, taxIdentificationNumber,       |
|               | website, sizeRange, logoUrl, activeJobsCount,    | internalCreditRating, contractTerms,        |
|               | verified, status, updatedAt                      | paymentMethods, billingContactDetails       |
+---------------+--------------------------------------------------+---------------------------------------------+
| DOCUMENT      | id, title, documentCategory, companyId,          | rawDocumentBinary, encryptionKeys,          |
|               | candidateId, applicationId, originalFilename,    | confidentialMedicalNotes, unredactedSSN,    |
|               | mimeType, fileSize, isPublic, contentSummary     | backgroundCheckFullReport                   |
+----------------------------------------------------------------------------------------------------------------+
```

---

### 3. Detailed Verification of Candidate Privacy

#### 3.1 `CandidateSearchProjection` (Database Entity)
The projection entity `com.hyrrapp.search.model.CandidateSearchProjection` defines only 12 fields:
- `id` (Long, PK)
- `userId` (Long, unique)
- `fullName` (String, indexed)
- `headline` (String, indexed)
- `location` (String, indexed)
- `skills` (TEXT, parsed into token list)
- `experienceYears` (Integer)
- `currentCompany` (String)
- `avatarUrl` (String, public CDN link)
- `publicProfile` (Boolean, default true)
- `searchable` (Boolean, default true)
- `updatedAt` (LocalDateTime)

All private contact details (`email`, `phone`, `streetAddress`), sensitive identity attributes (`ssn`, `birthDate`), and compensation figures are entirely excluded from the database schema and projection model.

#### 3.2 `CandidateSearchDocumentMapper` (OpenSearch Document Generator)
In `com.hyrrapp.search.document.CandidateSearchDocumentMapper`:
- Evaluates `isPublic = publicProfile && searchable`.
- Sets document visibility: `isPublic ? SearchVisibility.PUBLIC : SearchVisibility.PRIVATE`.
- Only sanitized display attributes (`headline`, `location`, `skills`, `experienceYears`, `currentCompany`, `avatarUrl`) are packaged into `SearchDocumentEnvelope.attributes`.
- In `LocalProjectionSearchEngine`:
  ```java
  filter(c -> Boolean.TRUE.equals(c.getSearchable()) && Boolean.TRUE.equals(c.getPublicProfile()))
  ```
  Profiles marked non-searchable or private are systematically excluded from search results.

#### 3.3 `UniversalSearchHitDto` and `CategoryResultDto` (Client API Payloads)
When search hits are serialized to the frontend:
- `UniversalSearchHitDto` only exposes `title` (fullName), `subtitle` (headline), `summary`, `location`, `navigationPath`, and sanitized `metadata`.
- `CandidateSearchResultDto` only exposes public identity and skill attributes.
- Direct contact details are completely unavailable from search hits. Reaching a candidate requires using authorized application or messaging workflows that enforce consent and subscription quotas.

---

### 4. Search Snippet & Highlighting Minimization
- Highlights generated by OpenSearch Multi-Field Retrieval Engine are restricted to explicitly mapped search fields: `title`, `headline`, `skills`, `description`, `department`.
- No internal metadata fields, comments, or private attributes are indexed with highlight vectors.
- Automated tests verify that `CandidateSearchResultDto` responses do not include any non-essential personal attributes.

