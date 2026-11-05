# Notification & Operational Readiness — Module 48

## 1. Operational SLA Monitoring
HirrApp tracks employer commitments to maintain recruitment accountability:
- `application_response_commitments` indexes `expected_response_date` and `(company_id, status)`.
- Scheduled batch routines query `findAllOverdueUpcoming(LocalDateTime.now())` to flag overdue commitments.
- Operational dashboards allow hiring managers to view commitments nearing deadline (e.g. within 24 hours).

## 2. Notification Integration
- When an employer creates or revises a response commitment, candidate notification events can be published via `DomainEventPublisher` (`ResponseCommitmentCreated`, `ResponseCommitmentRevised`).
- When a response commitment is fulfilled (`MET`), candidate communications log the accomplishment of the milestone.
- When an overdue threshold is crossed, internal alerts notify the assigned recruiter and hiring manager to resolve the commitment or provide a revised timeline with explanation.

