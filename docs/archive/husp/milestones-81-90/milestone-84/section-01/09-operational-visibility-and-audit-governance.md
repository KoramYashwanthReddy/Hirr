# HUSP Module 84: Search Abuse Detection and Intelligent Query Protection

## Document 09 — Operational Visibility, Audit Governance & Administrative Console

---

### 1. Administrative Search Governance Console

Security and search platform teams require real-time visibility into incoming search traffic patterns, active restrictions, detected incidents, and query complexity distributions. 

Module 84 embeds the **Search Abuse & Intelligent Query Protection Dashboard** directly into the Super Admin Search Governance interface (`frontend/app/superadmin/search-governance/index.html`):

```mermaid
flowchart TD
    subgraph UI [Search Governance Console - Abuse Protection Tab]
        OverviewCards[Telemetry Overview Cards: Rate Limits, Incidents, Active Bans]
        Sandbox[Pre-Flight Query Complexity Sandbox]
        RestrictionsTable[Active Search Restrictions Table + Release Action]
        AddModal[Add Administrative Restriction Modal]
        IncidentLog[Real-Time Security Incident Stream]
    end

    subgraph API [Governance REST Endpoints]
        GET_Overview[/api/v1/search/governance/abuse/overview]
        GET_Incidents[/api/v1/search/governance/abuse/incidents]
        GET_Restrictions[/api/v1/search/governance/abuse/restrictions]
        POST_Restrictions[/api/v1/search/governance/abuse/restrictions]
        DELETE_Restrictions[/api/v1/search/governance/abuse/restrictions/{id}]
        POST_Validate[/api/v1/search/governance/abuse/validate-query]
    end

    OverviewCards --> GET_Overview
    IncidentLog --> GET_Incidents
    RestrictionsTable --> GET_Restrictions
    AddModal --> POST_Restrictions
    RestrictionsTable --> DELETE_Restrictions
    Sandbox --> POST_Validate
```

---

### 2. Dashboard Components & Capabilities

1. **Abuse Protection Overview Cards**:
   - `Protection State`: Shows global status (`ACTIVE`, `ENFORCING`), Redis status, and active enforcement policies.
   - `Candidate Search Velocity`: Current requests/min and headroom vs limit (60 req/min).
   - `Suggestions & Autocomplete Velocity`: Current requests/min vs limit (120 req/min).
   - `Security Incidents (24h)`: Count of flagged events categorized by risk level (`NORMAL`, `SUSPICIOUS`, `HIGH_RISK`).
   - `Active Restrictions`: Real-time count of blocked or throttled actors/IPs.

2. **Pre-Flight Query Complexity Sandbox**:
   - Allows platform engineers, recruiters, and administrators to test any arbitrary search query string before submission.
   - Instantly computes AST depth, term count, leading wildcards, disjunctions, and composite risk rating.
   - Highlights specific syntax violations and presents constructive optimization advice.

3. **Active Restrictions Management**:
   - Displays all currently enforced restrictions (`REST-*`).
   - Lists Target Actor, Client IP, Target Scope (`ALL`, `CANDIDATES`, `EXPORTS`), Enforcement Action (`BLOCK`, `THROTTLE`), Reason, Created At, and Expires At.
   - Includes one-click **"Release Restriction"** button with immediate cache invalidation and audit log generation.

4. **Add Restriction Modal**:
   - Allows authorized SuperAdmins to instantly restrict an abusive actor or IP address with custom duration (e.g. 15m, 1h, 24h, permanent) and mandatory justification note.

5. **Security Incident Audit Log**:
   - Comprehensive searchable tabular stream of all detected security incidents.
   - Displays Timestamp, Incident ID, Risk Level badge, Category tag, Actor, IP, and Evidence payload.

---

### 3. Enterprise Auditing & Compliance Standards

The search abuse subsystem adheres to SOC 2 Type II, ISO 27001, and GDPR Article 32 requirements:
* **Log Retention**: Incident logs are preserved with cryptographic hashes to prevent post-incident tampering.
* **PII Masking**: Captured query samples sanitize candidate social security numbers, passwords, and payment information before serialization into incident logs.
* **Dual-Control Auditing**: Administrative actions require elevated `ROLE_SUPER_ADMIN` or `ROLE_SECURITY_ADMIN` permissions.

