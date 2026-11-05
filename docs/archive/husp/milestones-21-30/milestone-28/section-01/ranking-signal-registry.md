# HUSP Module 28 — Ranking Signal Registry Report

## 1. Company Ranking Signal Registry (`SearchEntityType.COMPANY`)

| Signal Identifier | Source Field | Nature | Required | Weight / Boost | Boundary Constraint |
|---|---|---|---|---|---|
| `RETRIEVAL_BASE_SCORE` | OpenSearch `_score` | Numeric BM25 | Yes | $\le 10,000.0d$ | Sanitized $\ge 0.0$, finite, not NaN |
| `COMPANY_NAME_MATCH` | `name` / `title` | Text phrase / token | No | $+2.50d$ phrase, $+1.00d$ token | Max $+2.50d$, length $\le 256$ |
| `INDUSTRY_SECTOR_MATCH`| `industry` | Text token / synonym | No | $+1.50d$ token, $+0.75d$ syn | Max $+2.25d$, length $\le 256$ |
| `LOCATION_QUERY_ALIGNMENT`| `location` | Text token | No | $+0.50d$ | Length $\le 256$ |
| `DESCRIPTION_QUERY_MATCH`| `description` | Text token | No | $+0.50d$ | Length $\le 1024$ |

### Excluded / Prohibited Company Signals
* `activeJobsCount`: Popularity metric, strictly prohibited from query relevance boosting.
* `verified`: Organizational badge, prohibited from relevance boosting.
* `subscriptionTier` / `accountTier`: Prohibited commercial bias.
* `paidPromotion` / `advertisingWeight`: Prohibited commercial bias.
* `sizeRange`, `website`, `logoUrl`: Display / faceted metadata only.

---

## 2. Document Ranking Signal Registry (`SearchEntityType.DOCUMENT`)

| Signal Identifier | Source Field | Nature | Required | Weight / Boost | Boundary Constraint |
|---|---|---|---|---|---|
| `RETRIEVAL_BASE_SCORE` | OpenSearch `_score` | Numeric BM25 | Yes | $\le 10,000.0d$ | Sanitized $\ge 0.0$, finite, not NaN |
| `DOCUMENT_TITLE_MATCH` | `title` / `title.raw` | Text phrase / token | No | $+2.50d$ phrase, $+1.00d$ token | Max $+2.50d$, length $\le 256$ |
| `DOCUMENT_CATEGORY_MATCH`| `documentCategory` | Text token / synonym | No | $+1.50d$ | Max $+1.50d$, length $\le 256$ |
| `FILENAME_MATCH` | `originalFilename` | Text token | No | $+1.00d$ | Max $+1.00d$, length $\le 256$ |

### Excluded / Prohibited Document Signals
* `companyId`: Mandatory tenant isolation context filter; cannot be used as an additive score boost.
* `candidateId`: Privacy-protected identifier; strictly prohibited from relevance boosting.
* `candidateName`, `candidateEmail`, `candidatePii`: Prohibited private data.
* `fileSize`, `mimeType`, `verificationStatus`: Storage & administrative metadata; excluded from boosting.
* `fileChecksum`, `ownerId`, `applicationId`: Internal system attributes; excluded from search hits and scoring.

