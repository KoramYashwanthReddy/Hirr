# HUSP Module 28 — Domain Inventory Report

## 1. Domain Overview

Module 28 governs query-relevance ranking across two distinct business domains in HirrApp:
1. **Company & Organization Search** (`SearchEntityType.COMPANY`): Canonical index `hirrapp_companies_v1`, read alias `hirrapp_companies_read`.
2. **Recruitment Document & Content Search** (`SearchEntityType.DOCUMENT`): Canonical index `hirrapp_documents_v1`, read alias `hirrapp_documents_read`.

---

## 2. Company Domain (`SearchEntityType.COMPANY`)

### Canonical Storage and Mapping
* **Authoritative Store**: `hyrrapp-company-service` / PostgreSQL table `search_company_projections`.
* **Search Representation**: OpenSearch index `hirrapp_companies_v1` mapped by `companies-index-v1.json`.
* **Result DTO**: `CompanySearchResultDto`.

### Field Inventory & Classification

| Field | Source Mapping | Analyzer / Normalizer | Relevance Role | Approved Weight |
|---|---|---|---|---|
| `score` | OpenSearch `_score` / BM25 | Multi-field match | Base Retrieval Score | $\le 10,000.0$ |
| `name` | `title`, `title.raw` | `company_name_analyzer` | Name phrase / token match | $+2.50$ phrase, $+1.00$ token |
| `industry` | `attributes.industry` | Keyword normalizer | Industry / sector alignment | $+1.50$ token, $+0.75$ synonym |
| `location` | `attributes.location` | Keyword normalizer | Location match | $+0.50$ |
| `description` | `content` | Text analyzer | Description lexical match | $+0.50$ |
| `status` | `status` | Keyword | Lifecycle Eligibility | `ACTIVE` required |
| `activeJobsCount` | `attributes.activeJobsCount` | Integer | Non-relevance display/sort | $0.0$ (Prohibited) |
| `verified` | `attributes.verified` | Boolean | Non-relevance display | $0.0$ (Prohibited) |
| `sizeRange` | `attributes.sizeRange` | Keyword | Non-relevance filter/display | $0.0$ (Prohibited) |
| `website` | `attributes.website` | Keyword | Non-relevance display | $0.0$ (Prohibited) |
| `logoUrl` | `attributes.logoUrl` | Keyword | Non-relevance display | $0.0$ (Prohibited) |

---

## 3. Recruitment Document Domain (`SearchEntityType.DOCUMENT`)

### Canonical Storage and Mapping
* **Authoritative Store**: `hyrrapp-core-backend` / PostgreSQL table `search_document_projections`.
* **Search Representation**: OpenSearch index `hirrapp_documents_v1` mapped by `documents-index-v1.json`.
* **Result DTO**: `DocumentSearchResultDto`.

### Field Inventory & Classification

| Field | Source Mapping | Analyzer / Normalizer | Relevance Role | Approved Weight |
|---|---|---|---|---|
| `score` | OpenSearch `_score` / BM25 | Multi-field match | Base Retrieval Score | $\le 10,000.0$ |
| `title` | `title`, `title.raw` | `document_name_analyzer` | Title phrase / token match | $+2.50$ phrase, $+1.00$ token |
| `documentCategory` | `attributes.documentCategory`| Keyword normalizer | Category query alignment | $+1.50$ token/synonym |
| `originalFilename`| `attributes.originalFilename`| `document_name_analyzer` | Filename token match | $+1.00$ |
| `companyId` | `companyId` | Keyword / Long | Tenant Boundary Guard | Mandatory match |
| `isActive` | `attributes.isActive` | Boolean | Lifecycle Eligibility | `true` required |
| `candidateId` | `attributes.candidateId` | Long | Privacy-restricted | $0.0$ (Prohibited) |
| `fileSize` | `attributes.fileSize` | Long | Non-relevance display/sort | $0.0$ (Prohibited) |
| `mimeType` | `attributes.mimeType` | Keyword | Non-relevance display | $0.0$ (Prohibited) |
| `verificationStatus`| `attributes.verificationStatus` | Keyword | Non-relevance display | $0.0$ (Prohibited) |

---

## 4. Note on `RECRUITMENT_CONTENT`

In `CanonicalIndexRegistry`, 4 index families are actively managed: `CANDIDATE`, `JOB`, `COMPANY`, and `DOCUMENT`.
`RECRUITMENT_CONTENT` exists in `SearchEntityRegistry` as a metadata placeholder for potential future unstructured content indexes. For Module 28, recruitment documents and recruitment content are processed through `SearchEntityType.DOCUMENT`. Standalone content indexing without document encapsulation is deferred to future platform phases.

