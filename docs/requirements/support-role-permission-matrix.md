# HirrApp Enterprise Support Role-Permission Matrix

## 1. Overview & Principle of Least Privilege

The HirrApp Enterprise Support Platform integrates with existing core roles while defining dedicated support operational roles. Access control follows strict least-privilege principles, company tenant isolation, and cryptographic auditability.

Permission States:
- **`ALLOWED`**: Role is explicitly authorized to perform the action within its defined resource scope.
- **`DENIED`**: Action is strictly forbidden. Any attempt raises a security alert.
- **`CONDITIONAL`**: Action is authorized only when predefined ownership, company tenancy, or dual-control thresholds are met.

---

## 2. Comprehensive Matrix

| Role Code | Role Type | Domain | Action / Capability | Permission State | Resource Scope & Conditions | Governing Requirement |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `ROLE_USER` / `CANDIDATE` | Existing | `TICKET` | `CREATE_OWN` | `ALLOWED` | Own account / jobseeker scope | `SUP-FR-0001` |
| `ROLE_USER` / `CANDIDATE` | Existing | `TICKET` | `VIEW_OTHERS` | `DENIED` | Cross-tenant / other candidates | `SUP-SEC-0001` |
| `ROLE_USER` / `CANDIDATE` | Existing | `CONVERSATION` | `APPEND_MESSAGE` | `ALLOWED` | Own active tickets only | `SUP-FR-0003` |
| `ROLE_RECRUITER` | Existing | `TICKET` | `CREATE_RECRUITER_TICKET` | `ALLOWED` | Assigned company context only | `SUP-FR-0001` |
| `ROLE_RECRUITER` | Existing | `TICKET` | `VIEW_COMPANY_TICKETS` | `CONDITIONAL` | Must have recruiter company membership | `SUP-SEC-0001` |
| `ROLE_COMPANY_ADMIN` | Existing | `TICKET` | `VIEW_ALL_COMPANY_TICKETS`| `ALLOWED` | Company organization scope | `SUP-SEC-0001` |
| `ROLE_COMPANY_ADMIN` | Existing | `BILLING` | `REQUEST_REFUND` | `CONDITIONAL` | Requires company owner approval | `SUP-BR-0002` |
| `ROLE_COMPANY_OWNER` | Existing | `BILLING` | `APPROVE_BILLING_DISPUTE` | `ALLOWED` | Company tenant root | `SUP-BR-0002` |
| `ROLE_COMPANY_OWNER` | Existing | `TICKET` | `EXPORT_AUDIT_LOGS` | `ALLOWED` | Company tickets & conversation logs | `SUP-NFR-0002` |
| `ROLE_SUPPORT_AGENT` | Dedicated | `TICKET` | `VIEW_ASSIGNED_QUEUE` | `ALLOWED` | Assigned queue & triage pool | `SUP-FR-0002` |
| `ROLE_SUPPORT_AGENT` | Dedicated | `TICKET` | `RESPOND_CUSTOMER` | `ALLOWED` | Assigned tickets | `SUP-FR-0002` |
| `ROLE_SUPPORT_AGENT` | Dedicated | `TICKET` | `ADD_INTERNAL_NOTE` | `ALLOWED` | Immutable agent note | `SUP-FR-0002` |
| `ROLE_SUPPORT_AGENT` | Dedicated | `BILLING` | `ISSUE_DIRECT_REFUND` | `DENIED` | Requires Specialist / Lead approval | `SUP-BR-0002` |
| `ROLE_SUPPORT_SPECIALIST`| Dedicated | `BILLING` | `EXECUTE_REFUND_ADJUSTMENT`| `CONDITIONAL` | Max $500; dual approval >$500 | `SUP-BR-0002` |
| `ROLE_SUPPORT_SPECIALIST`| Dedicated | `SECURITY` | `ISOLATE_FRAUD_TICKET` | `ALLOWED` | Trust & Safety vault | `SUP-SEC-0002` |
| `ROLE_SUPPORT_LEAD` | Dedicated | `TICKET` | `OVERRIDE_SLA_POLICY` | `ALLOWED` | Logged with supervisor rationale | `SUP-FR-0004` |
| `ROLE_SUPPORT_LEAD` | Dedicated | `QUEUE` | `REBALANCE_QUEUES` | `ALLOWED` | Global support queues | `SUP-FR-0002` |
| `ROLE_SUPER_ADMIN` | Existing | `SYSTEM` | `GLOBAL_KILL_SWITCH` | `ALLOWED` | Enterprise emergency controls | `SUP-NFR-0002` |

