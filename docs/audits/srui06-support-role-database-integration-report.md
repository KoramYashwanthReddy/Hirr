# SRUI-06 — Support Role Database Integration, Schema Migration & Existing Identity Reuse Report

## 1. Executive Summary

This report documents the completion of **Module SRUI-06: Support Role Database Integration, Schema Migration & Existing Identity Reuse** within the HirrApp enterprise recruitment platform.

SRUI-06 establishes the approved, production-grade database foundation and JPA persistence layer for enterprise support roles. Crucially, SRUI-06 adheres strictly to the architectural mandate that **zero duplicate user or company identity systems are introduced**:
- All support assignments strictly anchor to the canonical `users` table via foreign key `REFERENCES users(id) ON DELETE CASCADE`.
- Scoped assignments optionally target existing tenant identifiers (`companies(id)` or team contexts).
- All 5 canonical support roles approved in SRUI-03/SRUI-05 (`SUPPORT_AGENT`, `SUPPORT_SPECIALIST`, `SUPPORT_MANAGER`, `SUPPORT_ADMIN`, `SUPPORT_AUDITOR`) are enforced by database check constraints and Java enums.
- Parity is maintained across Flyway migration scripts and `src/main/resources/db/schema.sql` (configured with `^^^` delimiter and Hibernate `ddl-auto: validate`).

---

## 2. Identity Architecture & Existing Structure Reuse

### 2.1 Reused Identity Entities
1. **Canonical User Identity**:
   - Class: `com.hyrrapp.modules.auth.entity.User`
   - Table: `users`
   - Key attributes: `id` (BIGINT), `email` (VARCHAR 100 UNIQUE), `role` (`Role.USER`, `Role.COMPANY_OWNER`, `Role.ADMIN`, etc.), `active` (BOOLEAN).
   - Relationship in Support Role Assignment:
     ```java
     @ManyToOne(fetch = FetchType.LAZY)
     @JoinColumn(name = "user_id", insertable = false, updatable = false)
     private User user;
     ```
2. **Canonical Tenant / Company Context**:
   - Table: `companies` (`id BIGINT`)
   - Reused via `scope_id` when `scope_type = 'COMPANY'`.

---

## 3. Database Migration & Schema Specification

### 3.1 Migration `V254_1__support_role_and_authority_bridge.sql`
- Located at [V254_1__support_role_and_authority_bridge.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/manual/V254_1__support_role_and_authority_bridge.sql).
- Key DDL and constraints:
  - Table `support_role_assignments`:
    - Columns: `id`, `assignment_id`, `user_id`, `user_email`, `support_role`, `scope_type`, `scope_id`, `status`, `effective_from`, `expires_at`, `assignment_reason`, `assigned_by`, `suspended_by`, `suspension_reason`, `revoked_by`, `revocation_reason`, `created_at`, `updated_at`.
    - Constraint `uk_user_support_role_scope UNIQUE (user_id, support_role, scope_type, scope_id)`.
    - Check Constraint `chk_sra_support_role`:
      `CHECK (support_role IN ('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR'))`
    - Check Constraint `chk_sra_status`:
      `CHECK (status IN ('ACTIVE', 'SUSPENDED', 'REVOKED', 'EXPIRED'))`
    - Check Constraint `chk_sra_scope_type`:
      `CHECK (scope_type IN ('GLOBAL', 'COMPANY', 'TEAM'))`
    - Performance indexes:
      `idx_sra_assignment_id`, `idx_sra_user_id`, `idx_sra_role_status`, `idx_sra_scope`, `idx_sra_status_expiry`, `idx_sra_user_status`.
  - Table `support_role_audit_log`:
    - Columns: `id`, `audit_id`, `assignment_id`, `user_id`, `action`, `previous_status`, `new_status`, `acting_admin`, `reason`, `timestamp`.
    - Indexes: `idx_sral_audit_id`, `idx_sral_assignment_id`, `idx_sral_user_id`, `idx_sral_timestamp`.

### 3.2 Schema Parity in `src/main/resources/db/schema.sql`
- Both tables, indexes, and check constraints were appended to [schema.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/schema.sql) using the required `^^^` delimiter, ensuring that production startup with `spring.sql.init.separator: ^^^` and Hibernate `ddl-auto: validate` succeed without schema mismatch.

---

## 4. JPA Persistence Implementation

### 4.1 Enums Created
1. [SupportRole.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/identity/entity/SupportRole.java):
   Enforces `SUPPORT_AGENT`, `SUPPORT_SPECIALIST`, `SUPPORT_MANAGER`, `SUPPORT_ADMIN`, `SUPPORT_AUDITOR`.
2. [SupportScopeType.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/identity/entity/SupportScopeType.java):
   Enforces `GLOBAL`, `COMPANY`, `TEAM`.
3. [SupportAssignmentStatus.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/identity/entity/SupportAssignmentStatus.java):
   Enforces `ACTIVE`, `SUSPENDED`, `REVOKED`, `EXPIRED`.

### 4.2 JPA Entities
1. [SupportRoleAssignmentEntity.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/identity/entity/SupportRoleAssignmentEntity.java):
   - Mapped to `support_role_assignments`.
   - Annotated with `@Entity`, `@Table`, `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)`.
   - Lazy relation to `User`: `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "user_id", insertable = false, updatable = false) private User user;`.
   - `@PrePersist` and `@PreUpdate` lifecycle callbacks for automated timestamps and defaults.
2. [SupportRoleAuditLogEntity.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/identity/entity/SupportRoleAuditLogEntity.java):
   - Mapped to `support_role_audit_log`.
   - Records audit action, acting admin, old/new status, timestamp, and foreign key reference to `assignment_id`.

### 4.3 Spring Data Repositories
1. [SupportRoleAssignmentRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/identity/repository/SupportRoleAssignmentRepository.java):
   - `findByAssignmentId(String assignmentId)`
   - `findByUserId(Long userId)`
   - `findByUserIdAndStatus(Long userId, SupportAssignmentStatus status)`
   - `findBySupportRole(SupportRole supportRole)`
   - `findBySupportRoleAndStatus(SupportRole supportRole, SupportAssignmentStatus status)`
   - `existsByUserIdAndSupportRoleAndScopeTypeAndScopeIdAndStatus(...)`
   - `@Query("SELECT s FROM SupportRoleAssignmentEntity s WHERE s.userId = :userId AND s.status = 'ACTIVE' AND (s.expiresAt IS NULL OR s.expiresAt > CURRENT_TIMESTAMP)") findActiveAssignmentsForUser(Long userId)`
2. [SupportRoleAuditLogRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/identity/repository/SupportRoleAuditLogRepository.java):
   - `findByAuditId(String auditId)`
   - `findByAssignmentIdOrderByTimestampDesc(String assignmentId)`
   - `findByUserIdOrderByTimestampDesc(Long userId)`

---

## 5. Automated Verification & Regression Testing

### 5.1 Backend JUnit Tests
- Suite: [SupportRoleAssignmentPersistenceTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/support/identity/SupportRoleAssignmentPersistenceTest.java)
  - `testPersistAndRetrieveAssignment`: Passed (verified foreign key to `User` and lazy loading).
  - `testAllApprovedSupportRoles`: Passed (verified all 5 canonical roles).
  - `testDuplicateAssignmentUniquenessConstraint`: Passed (verified `DataIntegrityViolationException` on duplicate role+scope).
  - `testFindActiveAssignmentsForUser`: Passed (verified exclusion of expired and suspended roles).
  - `testAuditLogPersistenceAndHistory`: Passed (verified audit log persistence and descending timestamp ordering).
- Existing Identity Suites:
  - `SupportIdentityControllerTest`: 5/5 Passed.
  - `SupportIdentityServiceTest`: 5/5 Passed.
- Total Backend Tests: 15/15 Passed (0 failures, 0 errors).

### 5.2 Node Governance Tests
- Suite: [srui06-database-integration-governance.test.mjs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/frontend/tests/srui06-database-integration-governance.test.mjs)
  - `SRUI-06 Database Migration V254_1 Governance`: Passed.
  - `SRUI-06 Schema.sql DDL Parity & Delimiter Governance`: Passed.
  - `SRUI-06 JPA Entities & Enums Governance`: Passed.
  - `SRUI-06 Spring Data Repositories Governance`: Passed.
- Combined Support Governance Suite: 66/66 Passed (0 failures).

---

## 6. Traceability Matrix

| Requirement | Implementation Artifact | Status |
| :--- | :--- | :--- |
| Zero Duplicate Identities | `SupportRoleAssignmentEntity.java` `@ManyToOne` to `User` | Verified |
| V254.1 Migration | `src/main/resources/db/manual/V254_1__support_role_and_authority_bridge.sql` | Verified |
| Check Constraints | Enforced on `support_role`, `status`, and `scope_type` | Verified |
| Unique Constraint | `uk_user_support_role_scope (user_id, support_role, scope_type, scope_id)` | Verified |
| Hibernate Validation Parity | `src/main/resources/db/schema.sql` updated with `^^^` delimiters | Verified |
| Spring Data Repositories | `SupportRoleAssignmentRepository` & `SupportRoleAuditLogRepository` | Verified |
| Integration Tests | `SupportRoleAssignmentPersistenceTest.java` (5 test cases) | 100% Pass |
| Governance Tests | `srui06-database-integration-governance.test.mjs` | 100% Pass |

