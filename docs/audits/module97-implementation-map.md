# Module 97 Implementation Map: Agent, Team, Queue & Department Performance Analytics

**Module:** Module 97  
**Phase:** Phase 20 — Analytics & Business Intelligence  
**System:** HirrApp Enterprise Support System  
**Implementation Date:** 2026-11-15  

---

## 1. Executive Summary & Objective

Module 97 implements an enterprise-grade, evidence-based performance analytics engine across four primary organizational dimensions:
1. **Support Agents**: Workload volume, active backlog, aging distribution, throughput trends, average and median resolution duration, reassignments, and attributable reopenings.
2. **Support Teams**: Workload distribution across team members, team throughput, backlog by priority, aging distribution, and resolution duration statistics.
3. **Specialist Queues**: Queue backlog, intake vs completion throughput, unassigned volume, priority breakdown, and aging distribution.
4. **Departments**: Department-wide workload, team-level contributions, priority and category breakdown, and organizational efficiency.
5. **Entity Performance Comparison**: Normalized side-by-side comparison across agents, teams, queues, or departments within identical reporting windows.

---

## 2. Invariants & Scope Governance

- **No Artificial Composite Scores**: Reject arbitrary "productivity scores" that distort workload differences across ticket categories or tiers.
- **Current vs Historical Ownership**: Current assignee represents current state; historical throughput uses explicit transition/assignment records where available.
- **Data Completeness Disclosures**: Where historical assignment history is missing or partial, disclosures are included in metadata rather than fabricating transitions.
- **Tenant Isolation**: Non-admin callers are strictly confined to their company scope.
- **Auditor Read-Only Access**: Support Auditors have comprehensive visibility but zero mutation permissions.

---

## 3. Database Migration

- File: `src/main/resources/db/manual/V295_11__agent_team_queue_department_performance_analytics.sql`
- Performance Indexes on `support_tickets`:
  - `idx_st_analytics_agent_status`: `(assigned_agent_id, status)`
  - `idx_st_analytics_team_status`: `(assigned_team_id, status)`
  - `idx_st_analytics_queue_status`: `(assigned_queue_id, status)`
  - `idx_st_analytics_agent_resolved`: `(assigned_agent_id, resolved_at)`
- Audit Logging Table:
  - `support_performance_analytics_audit_events`: logs report access, comparison requests, and data scope.

---

## 4. REST API Contract

Base Path: `/api/v1/support/analytics`

1. `GET /agents/performance` — Paginated and searchable agent performance metrics.
2. `GET /agents/{agentId}` — Detailed performance report for an individual agent.
3. `GET /teams/performance` — Team performance summaries, throughput, and member distributions.
4. `GET /teams/{teamId}` — Detailed team performance report.
5. `GET /queues/performance` — Queue throughput, backlog, and intake vs completion.
6. `GET /queues/{queueId}` — Detailed queue performance report.
7. `GET /departments/performance` — Department workload and team contribution metrics.
8. `GET /departments/{departmentId}` — Detailed department performance report.
9. `GET /performance/comparison` — Side-by-side performance comparison for selected entities.
10. `GET /performance/metric-definitions` — Metric dictionary, formulas, and attribution rules.

---

## 5. Security & Evaluator Methods

Added to `SupportSecurityEvaluator`:
- `canViewAgentPerformance()`
- `canViewTeamPerformance()`
- `canViewQueuePerformance()`
- `canViewDepartmentPerformance()`
- `canViewPerformanceComparison()`

