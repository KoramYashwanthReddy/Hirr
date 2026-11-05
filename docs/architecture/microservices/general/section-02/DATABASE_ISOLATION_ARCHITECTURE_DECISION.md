# Database Isolation Architecture Decision Record (ADR)

**Status:** Approved  
**Date:** 2026-10-24  
**Context:** HirrApp Enterprise Microservices Migration — Phase D (Module 17)  

## Context & Problem Statement

HirrApp requires independently deployable microservices with strict single-writer data ownership. We must choose an isolation topology that guarantees strong data ownership, operational independence, and least-privilege security without imposing prohibitive infrastructure overhead.

## Decision

We adopt **Option B: Separate Logical Databases on Managed PostgreSQL Clusters** as the primary production architecture target, supported by a **Transitional Multi-Schema Isolation Model (Option C)** during local developer setup and staging.

### Architecture Model Comparison:

| Evaluation Criteria | Option A: Separate Instances | Option B: Separate Logical Databases (Selected Target) | Option C: Separate Schemas (Transitional) |
|---|---|---|---|
| **Data Ownership** | Absolute physical isolation | Strict logical database boundary | Schema-level boundary |
| **Credential Isolation** | Separate host auth | Dedicated database roles & grants | Shared database credentials |
| **No Distributed Transactions** | Enforced by network boundary | Enforced by database boundary | Application-level discipline only |
| **Operational Overhead** | High (N instances, backups, CPU) | Moderate (single cluster, N DBs) | Low (single DB, N schemas) |
| **Blast Radius** | Fully isolated | Partially isolated (shared CPU/Disk) | Shared across all schemas |
| **Migration Feasibility** | Complex multi-stage cutover | Straightforward `pg_dump`/`pg_restore` | Trivial `ALTER TABLE SET SCHEMA` |

## Rationale

Separate logical databases (Option B) provide hard database-level connection boundaries, preventing cross-database queries and joins while allowing per-service user roles (`hyrrapp_notif_user`, `hyrrapp_bill_user`) with restricted grants. This achieves the microservices data boundary without requiring 10 separate PostgreSQL clusters.
