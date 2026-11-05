# MODULE 02 — OPEN QUESTIONS AND APPROVAL LOG

**Platform:** HirrApp Enterprise Talent & Recruitment Platform  
**Document Code:** RECRUIT-APPROVAL-LOG-02  
**Module:** Module 02 of 50 — Recruitment Decision Register & Business Rules Finalization  
**Phase:** Phase 1 — Recruitment Architecture, Requirements & Domain Foundation  
**Version:** 1.0.0-PROD-SPEC  
**Status:** ARCHITECTURE AUDITED & PROPOSED DEFAULTS CATALOGED  
**Author:** Principal Software Architect, Enterprise Risk Lead, Recruitment Product Analyst  

---

## 1. Approval Log & Governance Principles

In accordance with Module 02 execution rules, architectural and business decisions must distinguish between:
1. **APPROVED:** Decisions firmly established by existing system constraints, technical architecture, and authorized specifications.
2. **PROPOSED (Awaiting Product Owner Sign-Off):** Recommended defaults formulated by engineering that require explicit commercial or legal confirmation from the Product Owner before downstream production release.
3. **BLOCKED:** Areas where implementation cannot proceed due to external dependencies or conflicting directives.

---

## 2. Product Owner Approval Log

| Decision ID | Decision Title | Proposed Default Recommendation | Approval Status | Responsible Decision Maker | Downstream Consequences of Delay | Affected Roadmap Modules |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **REC-001** | Candidate Reapplication Cooldown Duration | **90 Calendar Days** per job requisition, configurable by employer between 30 and 365 days. | **PROPOSED DEFAULT** | Product Owner (Recruitment Experience) | If delayed, Module 06 & 13 will proceed with 90-day default encoded as a configurable database parameter. | Module 05, 06, 13, 14, 39 |
| **REC-002** | Concurrent Active Applications per Company | Maximum of **3 Active Applications** per company per candidate. | **PROPOSED DEFAULT** | Product Owner (Candidate Growth & Employer Brand) | If delayed, Module 05 & 09 will implement 3-application cap with configurable company override. | Module 05, 08, 09, 15, 38 |
| **REC-003** | Sub-Stage Hierarchy & Funnel Reporting | Every custom stage MUST map to one parent canonical enum (`APPLIED`..`HIRED`). | **APPROVED (Architectural Invariant)** | Principal Software Architect | Approved. Downstream Module 07 & 10 must enforce parent enum mapping. | Module 07, 10, 11, 14, 44 |
| **REC-004** | Candidate Profile vs. Application Snapshot Sync | Hybrid Model: Contact details sync live; qualifications & resume remain immutable snapshots. | **APPROVED (Compliance Invariant)** | Legal / Compliance & Architect | Approved. Complies with EEOC/OFCCP point-in-time review requirements. | Module 05, 09, 11, 33, 46 |
| **REC-005** | Preconditions for Canonical `HIRED` State | Strict Gate: Accepted Offer + Completed Mandatory Pre-Hire Tasks + Available Headcount. | **APPROVED (Data Integrity Invariant)** | Head of Engineering & Product Owner | Approved. Direct controller bypass in `HiringManagerController` deprecated. | Module 07, 14, 24, 27, 34, 41 |
| **REC-006** | Scorecard Blind Review for Panel Interviewers | Blind Review: Peer reviews locked until interviewer submits own scorecard; candidates blocked. | **APPROVED (Fair Hiring Safeguard)** | VP Talent Acquisition & Architect | Approved. Downstream Module 23 & 28 must implement blind review filter. | Module 08, 09, 20, 23, 28, 38 |
| **REC-007** | Candidate Counter-Offer & Negotiation Engine | Structured counter-proposal transitions offer to `UNDER_NEGOTIATION`; revised terms increment version. | **PROPOSED DEFAULT** | Product Owner (Enterprise Hiring) | If delayed, Module 25 & 26 will implement versioned negotiation engine as proposed. | Module 03, 11, 25, 26, 36, 39 |
| **REC-008** | External Calendar Outbox Reconciliation | Local booking committed immediately; background outbox worker retries external calendar sync. | **APPROVED (Reliability Invariant)** | Principal Software Architect | Approved. Eliminates external provider downtime as a blocker for internal booking. | Module 20, 21, 29, 30, 31, 40 |

---

## 3. Open Policy Questions & Jurisdictional Edge Cases

The following policy nuances depend on company operational jurisdiction or commercial strategy and are flagged for product management review:

### Question 1: Salary History Ban Compliance (US / EU Regulations)
* **Description:** In several US states (e.g. California, New York) and under the EU Pay Transparency Directive, employers are legally prohibited from asking candidates for their current or historical compensation.
* **Current System State:** `JobApplication.java` contains a field `private BigDecimal salary;` which is populated during application creation if supplied.
* **Proposed Technical Rule:**
  * Re-label this field in all candidate-facing forms as **"Target Desired Compensation"** (optional).
  * In jurisdictions where salary history questions are banned, hide historical salary input fields by default.
* **Target Resolution Module:** Module 05 (Candidate Ingestion) & Module 12 (Screening Rubrics).

### Question 2: Mandatory Rejection Feedback Disclosure (EU GDPR Article 22 & Fair Hiring)
* **Description:** Whether candidates in the European Union have the right to request the specific reasons for their rejection if automated qualification rules were evaluated during screening.
* **Current System State:** Internal rejection reasons are strictly hidden from candidates.
* **Proposed Technical Rule:**
  * Maintain internal confidentiality for raw reviewer scorecards.
  * Allow recruiters to select an approved, standardized "Candidate Feedback Category" (e.g. "Years of experience did not align with senior requirements") when dispatching rejection notices.
* **Target Resolution Module:** Module 17 (Screening Assessment) & Module 42 (Communication Templates).

### Question 3: Candidate Self-Rescheduling Window & Penalty
* **Description:** How many times can a candidate reschedule an interview, and what is the minimum advance notice required?
* **Current System State:** `InterviewController.rescheduleInterview` allows rescheduling at any time if caller is authenticated.
* **Proposed Technical Rule:**
  * Candidates may self-reschedule up to **2 times** per interview round.
  * Rescheduling requires a minimum of **12 hours advance notice**. Rescheduling within 12 hours prompts candidate to contact the recruiter directly.
* **Target Resolution Module:** Module 20 & Module 21 (Interview Scheduling).

---
*Approval Log Maintained as Live Governance Record for Roadmap Implementation.*

