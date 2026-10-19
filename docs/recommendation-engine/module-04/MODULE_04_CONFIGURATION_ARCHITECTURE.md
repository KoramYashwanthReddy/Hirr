# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 04: CONFIGURATION ARCHITECTURE SPECIFICATION

### 1. Architectural Scope & Roadmap Reconciliation
* **Module Identifier**: `REC-MOD-04`
* **Module Title**: Recommendation Configuration, Feature Flag Management & Security Enforcement
* **Primary Scope**:
  - Unifies the 40-Module Roadmap security and exclusion mandate with enterprise-grade runtime configuration and feature flag management.
  - Establishes typed configuration properties under `hyrrapp.recommendation` prefix with explicit bounds validation.
  - Supports persistent global application defaults alongside company-specific tenant overrides stored in PostgreSQL table `recommendation_configs`.
  - Integrates dynamic cache invalidation with Redis cache evictions to ensure configuration updates take immediate runtime effect without server restarts.

---

### 2. Configuration Hierarchy & Resolution Pipeline
The recommendation engine resolves effective configuration through a three-tier fallback hierarchy:

```mermaid
graph TD
    A[Incoming Request: Principal + Tenant Company ID] --> B{Tenant Row in DB?}
    B -- Yes --> C[Merge Tenant DB Overrides]
    B -- No --> D{Global Row in DB?}
    D -- Yes --> E[Merge Global DB Settings]
    D -- No --> F[Apply Application Properties hyrrapp.recommendation.*]
    C --> G[Evaluate Feature Flag Engine Overrides]
    E --> G
    F --> G
    G --> H[Final Effective RecommendationConfigResponse]
```

#### Hierarchy Precedence Order:
1. **Feature Evaluation Engine Overrides** (highest priority runtime circuit breakers).
2. **Database Tenant Override** (`recommendation_configs` row where `company_id = :targetCompanyId`).
3. **Database Global Settings** (`recommendation_configs` row where `company_id IS NULL`).
4. **Application Properties** (`hyrrapp.recommendation.*` defined in `application.yml` or defaults in `RecommendationConfigProperties`).

---

### 3. Configurable Domain Parameters & Boundaries

| Parameter Key | Type | Default Value | Min Boundary | Max Boundary | Description |
|---|---|---|---|---|---|
| `engineEnabled` | Boolean | `true` | - | - | Master circuit breaker for entire recommendation system |
| `jobsEnabled` | Boolean | `true` | - | - | Enables job recommendation feeds for job seekers |
| `similarJobsEnabled` | Boolean | `true` | - | - | Enables similar job carousels on job detail pages |
| `companiesEnabled` | Boolean | `true` | - | - | Enables company exploration and follow recommendations |
| `peopleEnabled` | Boolean | `true` | - | - | Enables recruiter and peer network discovery |
| `candidatesEnabled` | Boolean | `true` | - | - | Talent acquisition feed: recommended candidate profiles |
| `skillsEnabled` | Boolean | `true` | - | - | Enables skill gap recommendations |
| `careerGrowthEnabled` | Boolean | `true` | - | - | Career pathway and milestone recommendations |
| `hiringActionsEnabled` | Boolean | `true` | - | - | Recruiter actionable recommendations |
| `interviewPrepEnabled` | Boolean | `true` | - | - | Interview preparation question recommendations |
| `defaultPageSize` | Integer | `20` | `1` | `50` | Default batch size for pagination |
| `maxPageSize` | Integer | `50` | `1` | `100` | Maximum limit enforced server-side |
| `minMatchScore` | Integer | `35` | `0` | `100` | Minimum normalized match percentage threshold |
| `cacheTtlMinutes` | Integer | `30` | `1` | `1440` (24h) | Redis cache item expiration TTL |
| `refreshIntervalHours` | Integer | `24` | `1` | `168` (7d) | Background recalculation interval |

---

### 4. Concurrency & Optimistic Locking
`RecommendationConfig` extends `BaseEntity` and incorporates JPA `@Version private Long version;` to prevent lost updates when concurrent operators manage configuration through the admin console. Any concurrent stale write triggers `ObjectOptimisticLockingFailureException` and alerts the user.

---

### 5. Cache Invalidation Mechanics
Whenever `updateGlobalConfig` or `updateTenantConfig` executes successfully:
1. The new state is persisted in PostgreSQL within a `@Transactional` boundary.
2. `CacheInvalidationService` clears cached dashboard and recommendation keys.
3. Cache evictions take immediate effect across all running instances without requiring JVM restart.
