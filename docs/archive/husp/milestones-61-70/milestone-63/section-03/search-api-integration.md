# HirrApp Unified Search Platform (HUSP) — Module 63
## Search REST API Contracts and Integration Guide

### 1. Overview
Module 63 introduces REST endpoints under `/api/v1/search/query-builder` and `/api/v1/search/saved-queries`, seamlessly integrated into Spring Security with tenant extraction and role verification.

### 2. Query Builder Endpoints (`/api/v1/search/query-builder`)

#### 2.1. Get Searchable Fields
- **Endpoint**: `GET /api/v1/search/query-builder/fields?domain={JOB|CANDIDATE|COMPANY|DOCUMENT|UNIVERSAL}`
- **Security**: Authenticated user.
- **Description**: Returns all searchable fields for the specified domain, filtered according to caller's security role.
- **Response `200 OK`**:
```json
[
  {
    "field": "skills",
    "displayName": "Skills",
    "type": "MULTI_VALUE",
    "supportedOperators": [
      {"operator": "EQUALS", "symbol": "=", "unary": false, "requiresSecondaryValue": false},
      {"operator": "CONTAINS", "symbol": "contains", "unary": false, "requiresSecondaryValue": false},
      {"operator": "CONTAINS_ALL", "symbol": "contains all", "unary": false, "requiresSecondaryValue": false},
      {"operator": "CONTAINS_ANY", "symbol": "contains any", "unary": false, "requiresSecondaryValue": false},
      {"operator": "EXCLUDES", "symbol": "excludes", "unary": false, "requiresSecondaryValue": false},
      {"operator": "EXISTS", "symbol": "is not empty", "unary": true, "requiresSecondaryValue": false},
      {"operator": "NOT_EXISTS", "symbol": "is empty", "unary": true, "requiresSecondaryValue": false}
    ],
    "requiresRecruiterOrAdmin": false
  }
]
```

#### 2.2. Validate Query Expression
- **Endpoint**: `POST /api/v1/search/query-builder/validate`
- **Request Body**: `StructuredQueryBuilderRequest`
- **Response `200 OK`**:
```json
{
  "valid": true,
  "humanReadable": "(Skills contains \"Java\" AND Experience >= 3)",
  "compiledBooleanQuery": "(skills:\"Java\" AND experience:>=3)",
  "astValid": true,
  "validationMessages": []
}
```

#### 2.3. Preview Query Expression
- **Endpoint**: `POST /api/v1/search/query-builder/preview`
- **Request Body**: `StructuredQueryBuilderRequest`
- **Response `200 OK`**: Identical to `validate`, returning human-readable and Boolean previews.

#### 2.4. Execute Structured Query
- **Endpoint**: `POST /api/v1/search/query-builder/execute`
- **Request Body**: `StructuredQueryBuilderRequest`
- **Query Params**: `page=0&size=25&sort=relevance`
- **Response `200 OK`**: Standard `UnifiedSearchResult` payload with pagination metadata and matched entity items.

### 3. Saved Queries Endpoints (`/api/v1/search/saved-queries`)

#### 3.1. List Saved Queries
- **Endpoint**: `GET /api/v1/search/saved-queries?domain={domain}`
- **Response `200 OK`**: List of accessible `SavedSearchQueryDto` records (all shared queries in tenant + caller's private queries).

#### 3.2. Save New Query
- **Endpoint**: `POST /api/v1/search/saved-queries`
- **Request Body**: `SaveSearchQueryCommand`
```json
{
  "name": "Senior Cloud Architects",
  "description": "Candidates with AWS/GCP and Kubernetes experience",
  "domain": "CANDIDATE",
  "visibility": "SHARED_ORGANIZATION",
  "rootGroup": { ... },
  "tags": "Cloud,Infrastructure,Senior"
}
```
- **Response `201 Created`**: Saved `SavedSearchQueryDto`.

#### 3.3. Get Saved Query by ID
- **Endpoint**: `GET /api/v1/search/saved-queries/{id}`
- **Response `200 OK`**: `SavedSearchQueryDto`.

#### 3.4. Update Saved Query
- **Endpoint**: `PUT /api/v1/search/saved-queries/{id}`
- **Request Body**: `UpdateSearchQueryCommand`
- **Response `200 OK`**: Updated `SavedSearchQueryDto`.

#### 3.5. Duplicate Saved Query
- **Endpoint**: `POST /api/v1/search/saved-queries/{id}/duplicate`
- **Response `201 Created`**: New private `SavedSearchQueryDto` copy with caller as owner.

#### 3.6. Delete Saved Query
- **Endpoint**: `DELETE /api/v1/search/saved-queries/{id}`
- **Response `204 No Content`**.

#### 3.7. Execute Saved Query
- **Endpoint**: `POST /api/v1/search/saved-queries/{id}/execute`
- **Query Params**: `page=0&size=25`
- **Response `200 OK`**: Executes query with runtime revalidation and returns `UnifiedSearchResult`.

