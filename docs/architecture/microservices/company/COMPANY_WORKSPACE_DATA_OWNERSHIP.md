# COMPANY & WORKSPACE DATA OWNERSHIP & SCHEMA GOVERNANCE

**Authoritative Microservice:** `hyrrapp-company-service`  
**Database Identity:** `company_db`  
**Isolation Model:** Single-writer authority; dedicated database schema  

---

## 1. Single-Writer Authority Principles

1. **Exclusive Write Authority:** The Company & Workspace Service is the **only component** in the entire HirrApp platform permitted to perform INSERT, UPDATE, or DELETE operations on company and workspace tables.
2. **Direct DB Bypass Strictly Forbidden:** Monolith kernel, Job Service, Application Service, and Identity Service must NEVER connect directly to `company_db` or execute SQL against its tables.
3. **Scalar ID Linkages Only:** All external entity relationships (such as between a company member and a user, or a job posting and a workspace) are maintained exclusively using scalar IDs (`Long userId`, `Long companyId`, `Long workspaceId`).

---

## 2. Relational Schema Specification

### 2.1 Table: `companies`
Stores top-level enterprise organization records.

```sql
CREATE TABLE companies (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(255) NOT NULL,
    domain VARCHAR(255) NOT NULL,
    website VARCHAR(512),
    logo_url VARCHAR(512),
    description TEXT,
    industry VARCHAR(100),
    company_size VARCHAR(50),
    headquarters VARCHAR(255),
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    verification_status VARCHAR(50) NOT NULL DEFAULT 'UNVERIFIED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_company_domain UNIQUE (domain),
    CONSTRAINT uk_company_slug UNIQUE (slug)
);

CREATE INDEX idx_companies_domain ON companies(domain);
CREATE INDEX idx_companies_status ON companies(status);
```

### 2.2 Table: `workspaces`
Stores departmental or operational recruiting partitions within a company.

```sql
CREATE TABLE workspaces (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(255) NOT NULL,
    description TEXT,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_workspaces_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT uk_company_workspace_slug UNIQUE (company_id, slug)
);

CREATE INDEX idx_workspaces_company_id ON workspaces(company_id);
```

### 2.3 Table: `company_members`
Stores company-level user membership and roles. Severed from `users` entity.

```sql
CREATE TABLE company_members (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_members_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT uk_company_member UNIQUE (company_id, user_id)
);

CREATE INDEX idx_company_members_user_id ON company_members(user_id);
CREATE INDEX idx_company_members_company_role ON company_members(company_id, role);
```

### 2.4 Table: `workspace_members`
Stores workspace-level user assignments and roles.

```sql
CREATE TABLE workspace_members (
    id BIGSERIAL PRIMARY KEY,
    workspace_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_workspace_members_workspace FOREIGN KEY (workspace_id) REFERENCES workspaces(id) ON DELETE CASCADE,
    CONSTRAINT uk_workspace_member UNIQUE (workspace_id, user_id)
);

CREATE INDEX idx_workspace_members_user_id ON workspace_members(user_id);
CREATE INDEX idx_workspace_members_company_id ON workspace_members(company_id);
```

### 2.5 Table: `company_invitations`
Stores pending, accepted, or revoked invitations with hashed tokens.

```sql
CREATE TABLE company_invitations (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    email VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_invitations_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT uk_invitation_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_company_invitations_email ON company_invitations(email);
CREATE INDEX idx_company_invitations_company_status ON company_invitations(company_id, status);
```

### 2.6 Table: `company_audit_events`
Stores immutable audit trail for governance, compliance, and dispute resolution.

```sql
CREATE TABLE company_audit_events (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    actor_user_id BIGINT,
    action VARCHAR(100) NOT NULL,
    details TEXT,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_company_audit_events_company ON company_audit_events(company_id);
CREATE INDEX idx_company_audit_events_occurred ON company_audit_events(occurred_at);
```

---

## 3. Data Reconciliation and Invariant Checks

To verify data integrity across service boundaries prior to cutover, execute these read-only checks on a staging replica (never on port 5432):

```sql
-- Check 1: Ensure every company has at least one active COMPANY_OWNER
SELECT c.id, c.name 
FROM companies c
LEFT JOIN company_members cm ON c.id = cm.company_id AND cm.role = 'COMPANY_OWNER' AND cm.status = 'ACTIVE'
WHERE cm.id IS NULL;
-- Expected Result: 0 rows

-- Check 2: Ensure every company has exactly one default workspace
SELECT company_id, COUNT(*) 
FROM workspaces 
WHERE is_default = TRUE 
GROUP BY company_id 
HAVING COUNT(*) != 1;
-- Expected Result: 0 rows

-- Check 3: Ensure workspace members belong to the parent company
SELECT wm.id, wm.user_id, wm.company_id, w.company_id AS parent_company_id
FROM workspace_members wm
JOIN workspaces w ON wm.workspace_id = w.id
WHERE wm.company_id != w.company_id;
-- Expected Result: 0 rows
```
