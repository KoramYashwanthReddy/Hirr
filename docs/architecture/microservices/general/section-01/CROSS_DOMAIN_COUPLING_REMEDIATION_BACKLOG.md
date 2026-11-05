# Module 15 Remediation Backlog

## Prioritized Task Register for Modules 16, 17, and Subsequent Phases

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 15 of 50 — Cross-Domain JPA Coupling Inventory  
**Status:** Baseline Final  

---

| Backlog ID | Severity | Finding Reference | Description | Target Module | Verification Method |
|---|---|---|---|---|---|
| **REM-15-01** | **BLOCKER** | CPL-01 / REL-001 | Replace `@ManyToOne User user` and `Company company` in `CompanyMember` with scalar `Long userId`, `Long companyId` | **Module 16** | Unit tests + Schema compilation |
| **REM-15-02** | **BLOCKER** | CPL-02 / REL-014 | Replace `@OneToOne User user` in `UserProfile` and 25 profile entities with scalar `Long userId` | **Module 16** | Profile service compilation tests |
| **REM-15-03** | **BLOCKER** | CPL-03 / REL-026 | Remove `@OneToMany(cascade = CascadeType.ALL)` from `JobApplication` to `Interview` | **Module 16** | Application test suite |
| **REM-15-04** | **BLOCKER** | CPL-04 / REL-038 | Replace `@ManyToOne JobApplication application` in `Interview` with scalar `Long applicationId` | **Module 16** | Interview test suite |
| **REM-15-05** | **CRITICAL** | CPL-09 / FK-001..62 | Drop 62 cross-domain physical foreign keys in migration scripts; add scalar B-tree indexes | **Module 17** | `DatabaseMigrationGovernanceTest` |
| **REM-15-06** | **CRITICAL** | TX-001..136 | Sever cross-domain transactional boundaries; introduce Transactional Outbox pattern | **Module 18 / 19** | Outbox test suite |
| **REM-15-07** | **HIGH** | QRY-001..062 | Refactor 62 cross-domain JPQL queries to use scalar IDs and event-projected read models | **Module 16 / 17** | Repository query tests |
| **REM-15-08** | **HIGH** | RACC-001..061 | Replace 61 cross-domain repository writes with Kafka event publishing or internal REST endpoints | **Module 20 - 22** | Single-writer guardrail tests |
| **REM-15-09** | **MEDIUM** | DYN-01 | Convert `DynamicJobFormService` bean injection to HTTP Feign client for `hyrrapp-job-service` | **Module 23** | Dynamic form integration tests |
| **REM-15-10** | **MEDIUM** | CPL-05 | Consolidate duplicate `Company` and `JobPosting` entities between `superadmin` and domain packages | **Module 16** | Clean compile verification |
