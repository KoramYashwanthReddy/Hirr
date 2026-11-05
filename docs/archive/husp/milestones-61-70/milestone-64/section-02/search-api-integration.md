# HirrApp Unified Search Platform (HUSP) — Module 64
## Search REST API Contracts and Integration Guide

### 1. REST Endpoints Overview (`/api/v1/search/context`)

#### 1.1. Context Interpretation (`POST /api/v1/search/context/interpret`)
- **Purpose**: Evaluates an incoming query in light of session context, returning previews without executing OpenSearch queries.
- **Request Body**:
```json
{
  "sessionId": "sess-123",
  "query": "With Spring Boot experience",
  "domain": "CANDIDATE"
}
```
- **Response `200 OK`**: `ApiResponse<ContextualPreviewDto>`

#### 1.2. Contextual Search Execution (`POST /api/v1/search/context/execute`)
- **Purpose**: Interprets follow-up instruction and directly executes the resulting Boolean search against OpenSearch.
- **Request Body**: `ContextualInterpretationRequest`
- **Response `200 OK`**: `ApiResponse<GlobalSearchResponse>` containing matched entities and category breakdowns.

#### 1.3. Get Active Session Context (`GET /api/v1/search/context/session`)
- **Query Parameter**: `sessionId=sess-123`
- **Response `200 OK`**: `ApiResponse<SearchContextStateDto>` or null if no active session.

#### 1.4. Reset Context (`POST /api/v1/search/context/reset`)
- **Query Parameter**: `sessionId=sess-123`
- **Response `200 OK`**: `ApiResponse<SearchContextStateDto>` (cleared baseline context).

#### 1.5. Restore Context Snapshot (`POST /api/v1/search/context/restore`)
- **Query Parameters**: `sessionId=sess-123`, `targetVersion` (optional)
- **Response `200 OK`**: `ApiResponse<ContextualPreviewDto>` restoring context to earlier state.

#### 1.6. Remove Specific Condition (`DELETE /api/v1/search/context/conditions`)
- **Query Parameters**:
  - `sessionId=sess-123`
  - `conditionType=skill|location|experience|workMode|excludedSkill`
  - `conditionValue=Java`
- **Response `200 OK`**: `ApiResponse<ContextualPreviewDto>` with condition removed.

### 2. Backward Compatibility
- Ordinary keyword search, Module 61 Boolean syntax, Module 62 natural-language parsing, and Module 63 visual query builder remain 100% backward-compatible.
- Clients that do not provide a `sessionId` operate in standard single-turn search mode without disruption.

