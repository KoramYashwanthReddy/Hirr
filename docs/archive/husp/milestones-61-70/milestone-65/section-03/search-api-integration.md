# Module 65 — Search API Integration

## 1. REST API Endpoints Overview
Module 65 publishes 5 dedicated endpoints under `/api/v1/search/filters`:

### 1. `GET /api/v1/search/filters/definitions`
- **Purpose**: Discovers authorized dynamic filter definitions for a target domain.
- **Parameters**: `domain` (query param, default `JOB`).
- **Security**: Filters masked dynamically based on caller role.

### 2. `POST /api/v1/search/filters/validate`
- **Purpose**: Validates filter rule tree syntax, limits, and permissions.
- **Body**: `DynamicFilterRequest`.
- **Response**: `ApiResponse<DynamicFilterPreviewDto>`.

### 3. `POST /api/v1/search/filters/preview`
- **Purpose**: Generates dual preview (human-readable string + compiled Boolean query).
- **Body**: `DynamicFilterRequest`.
- **Response**: `ApiResponse<DynamicFilterPreviewDto>`.

### 4. `POST /api/v1/search/filters/execute`
- **Purpose**: Executes combined search (raw query + dynamic filters).
- **Body**: `DynamicFilterRequest` (includes pagination `page`, `size`, `sort`).
- **Response**: `ApiResponse<GlobalSearchResponse>`.

### 5. `POST /api/v1/search/filters/facets`
- **Purpose**: Retrieves dynamic facet distribution for filtered domain.
- **Body**: `DynamicFilterRequest`.
- **Response**: `ApiResponse<List<DynamicFacetResultDto>>`.

