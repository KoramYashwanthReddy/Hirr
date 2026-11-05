# Module 20 — Searchable Field Configuration

## 1. Server-Controlled Field Catalog (`SearchableFieldCatalog`)
Clients cannot select or override OpenSearch field paths. Every searchable field and `_source` fetch projection is controlled exclusively by `SearchableFieldCatalog` and verified against `opensearch/mappings/*-index-v1.json`.

### 1.1 `JOB` (`hirrapp_jobs_v1`)
| Logical Field | OpenSearch Field Path | Mapping Kind | Analyzer / Normalizer | Boost | Privacy Classification |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `titleRaw` | `title.raw` | `RAW_SUBFIELD` | `job_keyword_normalizer` | `4.0` | `PUBLIC` |
| `skills` | `attributes.skills` | `NORMALIZED_KEYWORD` | `job_keyword_normalizer` | `3.5` | `PUBLIC` |
| `title` | `title` | `ANALYZED_TEXT` | `job_title_analyzer` | `3.0` | `PUBLIC` |
| `skillsText` | `attributes.skillsText` | `ANALYZED_TEXT` | `job_text_analyzer` | `2.5` | `PUBLIC` |
| `companyName` | `attributes.companyName` | `ANALYZED_TEXT` | `job_title_analyzer` | `2.0` | `PUBLIC` |
| `location` | `attributes.location` | `ANALYZED_TEXT` | `job_title_analyzer` | `1.5` | `PUBLIC` |
| `department` | `attributes.department` | `ANALYZED_TEXT` | `job_title_analyzer` | `1.5` | `PUBLIC` |
| `content` | `content` | `ANALYZED_TEXT` | `job_text_analyzer` | `1.0` | `PUBLIC` |

### 1.2 `CANDIDATE` (`hirrapp_candidates_v1`)
| Logical Field | OpenSearch Field Path | Mapping Kind | Analyzer / Normalizer | Boost | Privacy Classification |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `fullNameRaw` | `title.raw` | `RAW_SUBFIELD` | `candidate_keyword_normalizer` | `4.0` | `RECRUITER_VISIBLE` |
| `skills` | `attributes.skills` | `NORMALIZED_KEYWORD` | `candidate_keyword_normalizer` | `3.5` | `RECRUITER_VISIBLE` |
| `fullName` | `title` | `ANALYZED_TEXT` | `candidate_name_analyzer` | `3.0` | `RECRUITER_VISIBLE` |
| `headline` | `attributes.headline` | `ANALYZED_TEXT` | `candidate_text_analyzer` | `2.5` | `RECRUITER_VISIBLE` |
| `skillsText` | `attributes.skillsText` | `ANALYZED_TEXT` | `candidate_text_analyzer` | `2.5` | `RECRUITER_VISIBLE` |
| `currentCompany` | `attributes.currentCompany` | `ANALYZED_TEXT` | `candidate_name_analyzer` | `1.5` | `RECRUITER_VISIBLE` |
| `location` | `attributes.location` | `ANALYZED_TEXT` | `candidate_name_analyzer` | `1.5` | `RECRUITER_VISIBLE` |
| `content` | `content` | `ANALYZED_TEXT` | `candidate_text_analyzer` | `1.0` | `RECRUITER_VISIBLE` |

### 1.3 `COMPANY` (`hirrapp_companies_v1`)
| Logical Field | OpenSearch Field Path | Mapping Kind | Analyzer / Normalizer | Boost | Privacy Classification |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `nameRaw` | `title.raw` | `RAW_SUBFIELD` | `company_keyword_normalizer` | `4.5` | `PUBLIC` |
| `name` | `title` | `ANALYZED_TEXT` | `company_name_analyzer` | `3.5` | `PUBLIC` |
| `industry` | `attributes.industry` | `NORMALIZED_KEYWORD` | `company_keyword_normalizer` | `2.5` | `PUBLIC` |
| `location` | `attributes.location` | `ANALYZED_TEXT` | `company_name_analyzer` | `1.5` | `PUBLIC` |
| `content` | `content` | `ANALYZED_TEXT` | `company_text_analyzer` | `1.0` | `PUBLIC` |

### 1.4 `DOCUMENT` (`hirrapp_documents_v1`)
| Logical Field | OpenSearch Field Path | Mapping Kind | Analyzer / Normalizer | Boost | Privacy Classification |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `titleRaw` | `title.raw` | `RAW_SUBFIELD` | `document_keyword_normalizer` | `4.0` | `TENANT_RESTRICTED` |
| `title` | `title` | `ANALYZED_TEXT` | `document_name_analyzer` | `3.0` | `TENANT_RESTRICTED` |
| `originalFilenameRaw` | `attributes.originalFilename.raw` | `RAW_SUBFIELD` | `document_keyword_normalizer` | `3.0` | `TENANT_RESTRICTED` |
| `originalFilename` | `attributes.originalFilename` | `ANALYZED_TEXT` | `document_name_analyzer` | `2.5` | `TENANT_RESTRICTED` |
| `documentCategory` | `attributes.documentCategory` | `NORMALIZED_KEYWORD` | `document_keyword_normalizer` | `2.0` | `TENANT_RESTRICTED` |
| `content` | `content` | `ANALYZED_TEXT` | `document_text_analyzer` | `1.0` | `TENANT_RESTRICTED` |

- **Excluded Internal Fields**: `attributes.fileChecksum` and `attributes.ownerId` are excluded from `DOCUMENT` `_source` includes and `DocumentSearchResultDto`.

