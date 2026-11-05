# Module 20 — Result Mapping and API Integration

## 1. Hit-to-DTO Mapping (`OpenSearchHitResultMapper`)
`OpenSearchHitResultMapper` translates OpenSearch `Hit<SearchDocumentEnvelope>` objects into approved typed DTOs:
- `JOB` -> `JobSearchResultDto` (`id`, `title`, `companyName`, `companyId`, `location`, `workMode`, `employmentType`, `experienceLevel`, `department`, `skills`, `salaryMin`, `salaryMax`, `currency`, `status`, `postedAt`, `easyApply`, `applicantCount`, `score`).
- `COMPANY` -> `CompanySearchResultDto` (`id`, `name`, `industry`, `location`, `description`, `website`, `sizeRange`, `logoUrl`, `activeJobsCount`, `verified`, `score`).
- `CANDIDATE` -> `CandidateSearchResultDto` (`id`, `userId`, `fullName`, `headline`, `location`, `skills`, `experienceYears`, `currentCompany`, `avatarUrl`, `score`).
- `DOCUMENT` -> `DocumentSearchResultDto` (`id`, `title`, `documentCategory`, `originalFilename`, `mimeType`, `fileSize`, `verificationStatus`, `companyId`, `candidateId`, `updatedAt`, `score`).

## 2. Canonical Identifier Resolution
Entity IDs are resolved from `SearchDocumentEnvelope.sourceId` (or parsed from `SearchDocumentId.parse(doc.getId()).getSourceId()` if `sourceId` is absent), ensuring internal OpenSearch composite document IDs (`job:101`, `document:901`) are never leaked as business entity IDs.

## 3. Unified Search API Integration (`DefaultUnifiedSearchExecutionAdapter`)
- When `OpenSearchMultiFieldRetrievalEngine.isOpenSearchRetrievalActive()` is true, `DefaultUnifiedSearchExecutionAdapter` routes `JOB`, `COMPANY`, `CANDIDATE`, and `DOCUMENT` requests through `OpenSearchMultiFieldRetrievalEngine` and populates `UnifiedSearchResponse.categories` under `"jobs"`, `"companies"`, `"candidates"`, and `"documents"`.
- Distinguishes empty successful searches (`total = 0`, `items = []`, HTTP `200 OK`) from OpenSearch timeouts or cluster failures (`SearchExecutionUnavailableException` -> HTTP `503 Service Unavailable`).

