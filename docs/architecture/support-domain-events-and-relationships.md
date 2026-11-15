# HirrApp Enterprise Support Domain Events & Context Relationships

## 1. Domain Event Catalog

| Event ID | Event Name | Producer Context | Consumer Contexts | Business Semantics | Sensitivity |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`EVT-TICKET-SUBMITTED-V1`** | `support.ticket.submitted` | `CTX-TICKET-CORE` | `CTX-QUEUE-ROUTING`, `CTX-SLA-ENGINE`, `CTX-AUDIT-PRIVACY` | A customer or company member created a new support ticket | `LOW_PII_PROTECTED` |
| **`EVT-TICKET-ASSIGNED-V1`** | `support.ticket.assigned` | `CTX-QUEUE-ROUTING` | `CTX-TICKET-CORE`, `CTX-AGENT-WORKSPACE`, `CTX-NOTIFICATIONS` | Ticket assigned to queue or agent | `INTERNAL_OPERATIONAL` |
| **`EVT-TICKET-STATUS-CHANGED-V1`**| `support.ticket.status_changed`| `CTX-TICKET-CORE` | `CTX-SLA-ENGINE`, `CTX-CONVERSATIONS`, `CTX-NOTIFICATIONS`, `CTX-AUDIT-PRIVACY` | Ticket lifecycle status transitioned | `INTERNAL_OPERATIONAL` |
| **`EVT-SLA-BREACH-WARNING-V1`** | `support.sla.breach_warning` | `CTX-SLA-ENGINE` | `CTX-QUEUE-ROUTING`, `CTX-NOTIFICATIONS` | 75% elapsed SLA threshold reached | `INTERNAL_OPERATIONAL` |
| **`EVT-SLA-BREACHED-V1`** | `support.sla.breached` | `CTX-SLA-ENGINE` | `CTX-TICKET-CORE`, `CTX-QUEUE-ROUTING`, `CTX-NOTIFICATIONS`, `CTX-AUDIT-PRIVACY` | SLA violated; auto-escalate | `HIGH_COMPLIANCE` |
| **`EVT-REFUND-APPROVED-V1`** | `support.billing.refund_approved`| `CTX-BILLING-SUPPORT` | `CTX-HIRRAPP-BILLING`, `CTX-AUDIT-PRIVACY`, `CTX-NOTIFICATIONS` | Dual-control refund approved | `CRITICAL_FINANCIAL` |
| **`EVT-FRAUD-REPORTED-V1`** | `support.trust.fraud_reported` | `CTX-TRUST-SAFETY` | `CTX-HIRRAPP-MODERATION`, `CTX-AUDIT-PRIVACY` | Scammer or fake job flagged | `CONFIDENTIAL_SECURITY`|
| **`EVT-INCIDENT-DECLARED-V1`** | `support.incident.declared` | `CTX-MAJOR-INCIDENTS` | `CTX-CUSTOMER-PORTAL`, `CTX-TICKET-CORE`, `CTX-NOTIFICATIONS` | P1 outage declared | `PUBLIC_COMMUNICATION` |

---

## 2. Context Relationship Map (Mermaid)

```mermaid
flowchart TD
    subgraph HirrApp_Platform["Authoritative HirrApp Core Services"]
        AUTH["Identity & Auth (hyrr_users)"]
        COMP["Company & Memberships (companies)"]
        BILL["Billing & Subscriptions (invoices)"]
    end

    subgraph Service_Support_Core["SVC-SUPPORT-CORE"]
        TICK["CTX-TICKET-CORE\nTicket & Case Management"]
        CONV["CTX-CONVERSATIONS\nTimelines & Notes"]
        SLA["CTX-SLA-ENGINE\nSLA & Escalation"]
        TECH["CTX-TECH-PROBLEM\nDiagnostic Cases"]
        BSUP["CTX-BILLING-SUPPORT\nDisputes & Refunds"]
    end

    subgraph Service_Queue_Router["SVC-QUEUE-ROUTER"]
        QUEUE["CTX-QUEUE-ROUTING\nQueue Allocation & Collision"]
    end

    subgraph Service_Knowledge_Base["SVC-KNOWLEDGE-BASE"]
        KB["CTX-KNOWLEDGE-BASE\nDeflection & CMS"]
    end

    subgraph Service_Trust_Safety["SVC-TRUST-SAFETY"]
        TS["CTX-TRUST-SAFETY\nFraud & Security Vault"]
    end

    subgraph Service_Incident_Manager["SVC-INCIDENT-MANAGER"]
        INC["CTX-MAJOR-INCIDENTS\nMajor Outages & Status"]
    end

    subgraph Service_Security_Audit["SVC-SECURITY-AUDIT"]
        AUD["CTX-AUDIT-PRIVACY\nAppend-Only Audit Vault"]
    end

    %% Interactions
    AUTH -.->|User Principal & JWT| TICK
    COMP -.->|Company Tenancy Isolation| TICK
    BILL -.->|Invoices & Subscriptions| BSUP

    TICK -->|support.ticket.submitted| QUEUE
    TICK -->|support.ticket.submitted| SLA
    QUEUE -->|support.ticket.assigned| TICK
    SLA -->|support.sla.breached| QUEUE
    TICK -->|Async Outbox Events| AUD
    CONV -->|Async Outbox Events| AUD
    TS -->|Restricted Security Audit| AUD
    TECH -->|Linked Problem Outage| INC
```

