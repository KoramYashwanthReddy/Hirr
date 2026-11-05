# MODULE 31 — REMEDIATION BACKLOG

**Module:** 31 of 50 — Calendar Integration & Working Hours Sync  
**Status:** Open Items for Future Optimizations  
**Date:** 2026-10-25  

---

## 1. Overview

While all 25 acceptance criteria for Module 31 have passed with full test coverage and enterprise security compliance, this document tracks future non-blocking enhancements, operational refinements, and provider sandbox optimizations for later migration phases.

---

## 2. Backlog Items

### REM-31-01: Real-Time Webhook Subscriptions (Google Push Notifications & Microsoft Graph Webhooks)
- **Priority:** Low (Scheduled for Phase J / Service Extraction)
- **Description:** Currently, calendar synchronization relies on scheduled incremental polling and on-demand synchronization checkpoints. Google Cloud Pub/Sub push notifications and Microsoft Graph webhook subscriptions can be added to receive immediate real-time delta notifications.
- **Prerequisites:** Publicly resolvable HTTPS endpoint or webhook tunnel; external provider developer console verification.

### REM-31-02: Advanced Free/Busy Batching Across Multi-Interviewer Panels
- **Priority:** Medium
- **Description:** When scheduling panel interviews with 3+ interviewers, availability computation evaluates each interviewer's schedule iteratively. Implementing batched multi-user free/busy graph queries (`users/findMeetingTimes` or Google Calendar `freeBusy.query`) will optimize latency for large panel rounds.

### REM-31-03: Provider Token Rotation Secret Manager Integration
- **Priority:** Low
- **Description:** Refresh and access tokens are currently encrypted in the database using AES-256 with environment-configured master keys. An AWS KMS, HashiCorp Vault, or GCP Secret Manager key-rotation envelope encryption hook can be integrated during infrastructure hardening.\n