# HirrApp Unified Search Platform (HUSP) — Module 63
## Saved Query Expressions Data Model and PostgreSQL Persistence

### 1. Overview
Saved query expressions provide persistent, version-controlled storage for complex search configurations. These expressions are stored natively in PostgreSQL table `search_saved_queries`, completely eliminating any reliance on ephemeral cache layers like Redis for permanent configuration storage.

### 2. Database Schema DDL (`services/hyrrapp-search-service/src/main/resources/schema.sql`)

```sql
-- Module 63: Advanced Search Saved Queries Table
CREATE TABLE IF NOT EXISTS search_saved_queries (
    id VARCHAR(64) PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    owner_id VARCHAR(64) NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    domain VARCHAR(32) NOT NULL DEFAULT 'UNIVERSAL',
    visibility VARCHAR(32) NOT NULL DEFAULT 'PRIVATE',
    schema_version INT NOT NULL DEFAULT 1,
    query_definition_json TEXT NOT NULL,
    compiled_boolean_query TEXT,
    human_readable_expression TEXT,
    tags VARCHAR(512),
    execution_count INT NOT NULL DEFAULT 0,
    last_executed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_saved_queries_tenant_owner ON search_saved_queries(tenant_id, owner_id);
CREATE INDEX IF NOT EXISTS idx_saved_queries_tenant_vis ON search_saved_queries(tenant_id, visibility);
CREATE INDEX IF NOT EXISTS idx_saved_queries_domain ON search_saved_queries(domain);
```

### 3. Entity Mapping (`com.hyrrapp.search.model.SavedSearchQuery`)

```java
@Entity
@Table(name = "search_saved_queries")
public class SavedSearchQuery {

    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "owner_id", nullable = false, length = 64)
    private String ownerId;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "domain", nullable = false, length = 32)
    private String domain;

    @Column(name = "visibility", nullable = false, length = 32)
    private String visibility;

    @Column(name = "schema_version", nullable = false)
    private int schemaVersion = 1;

    @Column(name = "query_definition_json", nullable = false, columnDefinition = "TEXT")
    private String queryDefinitionJson;

    @Column(name = "compiled_boolean_query", columnDefinition = "TEXT")
    private String compiledBooleanQuery;

    @Column(name = "human_readable_expression", columnDefinition = "TEXT")
    private String humanReadableExpression;

    @Column(name = "tags", length = 512)
    private String tags;

    @Column(name = "execution_count", nullable = false)
    private int executionCount = 0;

    @Column(name = "last_executed_at")
    private Instant lastExecutedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    ...
}
```

### 4. Data Dictionary

| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `VARCHAR(64)` | PK, NOT NULL | UUID identifier generated at creation time. |
| `tenant_id` | `VARCHAR(64)` | NOT NULL, INDEXED | Multi-tenant organization boundary. |
| `owner_id` | `VARCHAR(64)` | NOT NULL, INDEXED | User ID of the query creator. |
| `name` | `VARCHAR(255)` | NOT NULL | User-specified title (e.g. "Senior Cloud Architects"). |
| `description` | `TEXT` | NULLABLE | Detailed operational notes or criteria goals. |
| `domain` | `VARCHAR(32)` | NOT NULL, INDEXED | Target search domain (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`, `UNIVERSAL`). |
| `visibility` | `VARCHAR(32)` | NOT NULL, INDEXED | `PRIVATE` (owner only) or `SHARED_ORGANIZATION` (tenant-wide). |
| `schema_version`| `INT` | NOT NULL, DEFAULT 1 | Version of the serialized JSON payload format. |
| `query_definition_json` | `TEXT` | NOT NULL | Canonical serialized JSON of `ConditionGroupDto`. |
| `compiled_boolean_query` | `TEXT` | NULLABLE | Pre-compiled Module 61 Boolean expression. |
| `human_readable_expression`| `TEXT` | NULLABLE | User-facing textual expression. |
| `tags` | `VARCHAR(512)` | NULLABLE | Comma-delimited classification tags (e.g. `"Engineering,Priority"`). |
| `execution_count` | `INT` | NOT NULL, DEFAULT 0| Frequency counter incremented on each execution. |
| `last_executed_at`| `TIMESTAMP` | NULLABLE | Timestamp of the most recent execution. |
| `created_at` | `TIMESTAMP` | NOT NULL | Record creation audit timestamp. |
| `updated_at` | `TIMESTAMP` | NOT NULL | Record modification audit timestamp. |

### 5. Repository Design (`SavedSearchQueryRepository`)
The repository includes dedicated composite queries:
- `findAccessibleQueries(tenantId, ownerId, domain)`: Returns all queries in the tenant where `owner_id = :ownerId OR visibility = 'SHARED_ORGANIZATION'`.
- `findByTenantIdAndOwnerId(tenantId, ownerId)`: Returns private queries owned by the user.
- `findByIdAndTenantId(id, tenantId)`: Enforces strict tenant isolation on individual record retrieval.

