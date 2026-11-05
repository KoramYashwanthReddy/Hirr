# HirrApp Unified Search Platform (HUSP) — Module 63
## Saved Query Ownership, Sharing, and Access Control Architecture

### 1. Overview
The Saved Query subsystem implements strict enterprise access control governing how search configurations are shared, modified, duplicated, and executed across multi-tenant boundaries.

### 2. Access Control Model

```mermaid
flowchart TD
    REQ[Client Request] --> TENANT_CHECK{Tenant Match?}
    TENANT_CHECK -- No --> ERR_NOT_FOUND[Throw 404 / Access Denied]
    TENANT_CHECK -- Yes --> OP_TYPE{Operation Type}

    OP_TYPE -- Read/Execute --> SCOPE_CHECK{Owner OR Shared?}
    SCOPE_CHECK -- Owner --> ALLOW_READ[Permit Read/Execute]
    SCOPE_CHECK -- Shared Org --> ALLOW_READ
    SCOPE_CHECK -- Neither --> ERR_FORBIDDEN[Throw 403 Forbidden]

    OP_TYPE -- Update/Delete --> OWNER_CHECK{Is Owner or Admin?}
    OWNER_CHECK -- Yes --> ALLOW_WRITE[Permit Update/Delete]
    OWNER_CHECK -- No --> ERR_FORBIDDEN_WRITE[Throw 403 Forbidden]

    OP_TYPE -- Duplicate --> DUPLICATE_PERMIT[Create New Private Query with Caller as Owner]
```

### 3. Visibility Scopes
- **`PRIVATE`**:
  - Visible and executable only by the creator (`ownerId`).
  - Colleagues in the same tenant cannot see or execute the query.
  - Useful for individual recruiters refining specialized shortlists.
- **`SHARED_ORGANIZATION`**:
  - Accessible to all authenticated members of the same `tenantId`.
  - Enables team collaboration, standardized recruiting pipelines, and enterprise-wide skill queries.
  - Can be executed and duplicated by any team member.
  - Only the owner (or tenant admin) can modify or delete the shared expression.

### 4. Ownership Verification Invariants

#### 4.1. Reading and Listing
```java
List<SavedSearchQuery> queries = repository.findAccessibleQueries(tenantId, callerUserId, domain);
```
A user never sees saved queries belonging to other tenants, nor private queries belonging to other users within their own tenant.

#### 4.2. Modification and Deletion
When a user attempts `PUT /api/v1/search/saved-queries/{id}` or `DELETE /api/v1/search/saved-queries/{id}`:
```java
SavedSearchQuery query = repository.findByIdAndTenantId(id, tenantId)
    .orElseThrow(() -> new EntityNotFoundException("Saved query not found: " + id));

if (!query.getOwnerId().equals(callerUserId) && !isTenantAdmin(callerRole)) {
    throw new AccessDeniedException("You are not authorized to modify or delete this saved query.");
}
```

#### 4.3. Duplication Pattern
To facilitate customization without mutating shared assets:
```java
@Transactional
public SavedSearchQueryDto duplicateSavedQuery(String id, String tenantId, String callerUserId) {
    SavedSearchQuery original = getAccessibleQuery(id, tenantId, callerUserId);
    SavedSearchQuery copy = new SavedSearchQuery();
    copy.setId(UUID.randomUUID().toString());
    copy.setTenantId(tenantId);
    copy.setOwnerId(callerUserId); // Caller becomes owner
    copy.setName(original.getName() + " (Copy)");
    copy.setDescription(original.getDescription());
    copy.setDomain(original.getDomain());
    copy.setVisibility("PRIVATE"); // Duplicates default to private
    copy.setQueryDefinitionJson(original.getQueryDefinitionJson());
    copy.setCompiledBooleanQuery(original.getCompiledBooleanQuery());
    copy.setHumanReadableExpression(original.getHumanReadableExpression());
    copy.setTags(original.getTags());
    copy.setExecutionCount(0);
    return repository.save(copy).toDto();
}
```

### 5. Automated Verification Evidence
In `AdvancedSearchQueryBuilderTest.java`:
- `testCrossTenantSavedQueryAccessBlocked`: Verified that User A in Tenant 1 receives `404 Not Found` when attempting to access a query in Tenant 2.
- `testPrivateSavedQueryAccessDeniedToOtherUsers`: Verified that User B in Tenant 1 receives `AccessDeniedException` when attempting to access a `PRIVATE` query owned by User A.
- `testDuplicateSavedQuery`: Verified that duplicating a shared query creates a new independent entity with `owner_id = callerUserId` and `(Copy)` suffix.

