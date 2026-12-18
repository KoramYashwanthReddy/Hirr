import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { resolve } from 'node:path';

const projectRoot = process.cwd();

test('SRUI-06 Database Migration V254_1 Governance', () => {
  const migrationPath = resolve(projectRoot, 'src/main/resources/db/manual/V254_1__support_role_and_authority_bridge.sql');
  assert.ok(existsSync(migrationPath), 'Migration V254_1 must exist');

  const content = readFileSync(migrationPath, 'utf-8');
  assert.match(content, /CREATE TABLE IF NOT EXISTS support_role_assignments/i, 'Must define support_role_assignments');
  assert.match(content, /REFERENCES users\(id\)/i, 'Must reference users(id) for identity reuse');
  assert.match(content, /chk_sra_support_role/i, 'Must define chk_sra_support_role check constraint');
  assert.match(content, /SUPPORT_AGENT.*SUPPORT_SPECIALIST.*SUPPORT_MANAGER.*SUPPORT_ADMIN.*SUPPORT_AUDITOR/s, 'Must enforce 5 canonical roles');
  assert.match(content, /chk_sra_status/i, 'Must define chk_sra_status check constraint');
  assert.match(content, /chk_sra_scope_type/i, 'Must define chk_sra_scope_type check constraint');
  assert.match(content, /CREATE TABLE IF NOT EXISTS support_role_audit_log/i, 'Must define support_role_audit_log');
  assert.match(content, /REFERENCES support_role_assignments\(assignment_id\)/i, 'Audit log must reference assignment_id');
});

test('SRUI-06 Flyway Migration DDL Parity Governance', () => {
  const migrationPath = resolve(projectRoot, 'src/main/resources/db/migration/V1_57__consolidate_manual_modules_baseline.sql');
  assert.ok(existsSync(migrationPath), 'V1_57 consolidated Flyway migration must exist');

  const content = readFileSync(migrationPath, 'utf-8');
  assert.match(content, /CREATE TABLE IF NOT EXISTS support_role_assignments/i, 'V1_57 must include support_role_assignments');
  assert.match(content, /chk_sra_support_role.*SUPPORT_AGENT/s, 'V1_57 must enforce role check constraint');
  assert.match(content, /CREATE TABLE IF NOT EXISTS support_role_audit_log/i, 'V1_57 must include support_role_audit_log');
});

test('SRUI-06 JPA Entities & Enums Governance', () => {
  const entityDir = resolve(projectRoot, 'src/main/java/com/hyrrapp/modules/support/identity/entity');
  assert.ok(existsSync(resolve(entityDir, 'SupportRole.java')), 'SupportRole enum must exist');
  assert.ok(existsSync(resolve(entityDir, 'SupportScopeType.java')), 'SupportScopeType enum must exist');
  assert.ok(existsSync(resolve(entityDir, 'SupportAssignmentStatus.java')), 'SupportAssignmentStatus enum must exist');
  assert.ok(existsSync(resolve(entityDir, 'SupportRoleAssignmentEntity.java')), 'SupportRoleAssignmentEntity must exist');
  assert.ok(existsSync(resolve(entityDir, 'SupportRoleAuditLogEntity.java')), 'SupportRoleAuditLogEntity must exist');

  const roleContent = readFileSync(resolve(entityDir, 'SupportRole.java'), 'utf-8');
  assert.match(roleContent, /SUPPORT_AGENT/);
  assert.match(roleContent, /SUPPORT_SPECIALIST/);
  assert.match(roleContent, /SUPPORT_MANAGER/);
  assert.match(roleContent, /SUPPORT_ADMIN/);
  assert.match(roleContent, /SUPPORT_AUDITOR/);

  const assignmentContent = readFileSync(resolve(entityDir, 'SupportRoleAssignmentEntity.java'), 'utf-8');
  assert.match(assignmentContent, /@Entity/);
  assert.match(assignmentContent, /@Table\(\s*name\s*=\s*"support_role_assignments"/);
  assert.match(assignmentContent, /@ManyToOne\(fetch = FetchType.LAZY\)/, 'Must map User relationship with LAZY fetch');
  assert.match(assignmentContent, /uk_user_support_role_scope/, 'Must declare unique constraint');

  const auditContent = readFileSync(resolve(entityDir, 'SupportRoleAuditLogEntity.java'), 'utf-8');
  assert.match(auditContent, /@Entity/);
  assert.match(auditContent, /@Table\(\s*name\s*=\s*"support_role_audit_log"/);
});

test('SRUI-06 Spring Data Repositories Governance', () => {
  const repoDir = resolve(projectRoot, 'src/main/java/com/hyrrapp/modules/support/identity/repository');
  assert.ok(existsSync(resolve(repoDir, 'SupportRoleAssignmentRepository.java')), 'SupportRoleAssignmentRepository must exist');
  assert.ok(existsSync(resolve(repoDir, 'SupportRoleAuditLogRepository.java')), 'SupportRoleAuditLogRepository must exist');

  const repoContent = readFileSync(resolve(repoDir, 'SupportRoleAssignmentRepository.java'), 'utf-8');
  assert.match(repoContent, /findByAssignmentId/);
  assert.match(repoContent, /findByUserIdAndStatus/);
  assert.match(repoContent, /findBySupportRoleAndStatus/);
  assert.match(repoContent, /findActiveAssignmentsForUser/);
});
