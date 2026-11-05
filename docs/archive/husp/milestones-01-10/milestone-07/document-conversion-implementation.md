# MODULE 07: DOCUMENT CONVERSION IMPLEMENTATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 07 — People and Candidate Search Index  
**Date**: November 2026  

---

## 1. Mapper Architecture

The candidate document conversion pipeline is anchored by `CandidateSearchDocumentMapper` implementing `SearchDocumentMapper<CandidateSearchProjection>`.

### Class Responsibility
* **Authoritative Source**: `CandidateSearchProjection` (read replica from `search_candidate_projections`).
* **Target Output**: Canonical `SearchDocumentEnvelope` typed as `SearchEntityType.CANDIDATE`.
* **Deterministic ID**: Formatted as `candidate:{id}` via `SearchDocumentId`.

---

## 2. Transformation & Normalization Rules

### A. Skill Tokenization & Deduplication
Raw skill strings (e.g. `"Java, Spring Boot, OpenSearch; Distributed Systems, Java"`) undergo deterministic normalization:
1. Split by regex delimiter `[,;]+`
2. Individual tokens trimmed of leading/trailing whitespace
3. Empty tokens discarded
4. Deduplicated while preserving sequence order
5. Emitted as:
   - `attributes.skills`: Normalized List of tokens (`["Java", "Spring Boot", "OpenSearch", "Distributed Systems"]`) for keyword aggregation.
   - `attributes.skillsText`: Space-delimited string (`"Java Spring Boot OpenSearch Distributed Systems"`) for full-text BM25 matching.

### B. Title and Snippet Extraction
* **Title**: `fullName` trimmed, defaulting to `"Anonymous Candidate"` if absent or blank.
* **Headline**: Extracted to `attributes.headline`.
* **Content Aggregation**: Concatenates full name, headline, skills text, current company, and location into a unified searchable text corpus.

### C. Visibility Logic
* `publicProfile == true && searchable == true` $\rightarrow$ `SearchVisibility.PUBLIC`
* `publicProfile == false || searchable == false` $\rightarrow$ `SearchVisibility.PRIVATE`
* Unspecified or null flags default strictly to `false` $\rightarrow$ `SearchVisibility.PRIVATE`.

### D. Safe Null Handling
Optional candidate properties (`headline`, `location`, `currentCompany`, `avatarUrl`) default safely to empty strings or zeroes without throwing `NullPointerException`.

