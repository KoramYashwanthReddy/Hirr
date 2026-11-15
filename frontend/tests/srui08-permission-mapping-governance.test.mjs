/**
 * SRUI-08: Enterprise Support Fine-Grained Permissions & Role-to-Permission Mapping Governance Test
 * Validates canonical permissions catalog, role hierarchy, least-privilege boundaries,
 * auditor zero-mutation invariant, and schema/registry backward compatibility.
 */

import { describe, it } from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';

describe('SRUI-08 Support Permissions & Role-to-Permission Governance', () => {

  const permissionEnumPath = path.resolve('src/main/java/com/hyrrapp/modules/support/authorization/entity/SupportPermission.java');
  const registryClassPath = path.resolve('src/main/java/com/hyrrapp/modules/support/authorization/entity/SupportRolePermissionRegistry.java');
  const serviceImplPath = path.resolve('src/main/java/com/hyrrapp/modules/support/authorization/service/impl/SupportAuthorizationServiceImpl.java');
  const schemaSqlPath = path.resolve('src/main/resources/db/schema.sql');
  const jsonRegistryPath = path.resolve('src/main/resources/architecture/support-authorization-policy-registry.json');
  const testSuitePath = path.resolve('src/test/java/com/hyrrapp/modules/support/authorization/SupportPermissionMappingTest.java');

  it('Suite 1: Canonical SupportPermission Enum Architecture & Properties', () => {
    assert.strictEqual(fs.existsSync(permissionEnumPath), true, 'SupportPermission.java must exist');
    const content = fs.readFileSync(permissionEnumPath, 'utf8');

    // 29 canonical permissions
    const expectedPermissions = [
      'DASHBOARD_READ', 'TICKET_READ', 'TICKET_CREATE', 'TICKET_UPDATE',
      'TICKET_CLOSE', 'TICKET_ESCALATE', 'TICKET_REOPEN', 'TICKET_SELF_ASSIGN',
      'TICKET_ASSIGN', 'QUEUE_READ', 'QUEUE_MANAGE', 'WORKLOAD_READ',
      'WORKLOAD_MANAGE', 'WORKLOAD_SELF', 'CONVERSATION_READ', 'CONVERSATION_REPLY',
      'INTERNAL_NOTE_READ', 'INTERNAL_NOTE_CREATE', 'ATTACHMENT_READ', 'ATTACHMENT_UPLOAD',
      'ATTACHMENT_RESCAN', 'EVIDENCE_READ', 'RETENTION_MANAGE', 'REPLY_MANAGE',
      'IDENTITY_READ', 'IDENTITY_MANAGE', 'AUTHORIZATION_READ', 'AUTHORIZATION_MANAGE',
      'AUDIT_READ'
    ];

    for (const perm of expectedPermissions) {
      assert.ok(content.includes(perm), `SupportPermission enum must define ${perm}`);
    }

    // Naming convention: support.<domain>.<action>
    const permIdRegex = /"support\.[a-z_]+\.[a-z_]+"/g;
    const matches = content.match(permIdRegex) || [];
    assert.strictEqual(matches.length >= 29, true, `Must define at least 29 support.<domain>.<action> permission IDs, found ${matches.length}`);

    // Required methods
    assert.ok(content.includes('fromPermissionId'), 'Must provide fromPermissionId helper');
    assert.ok(content.includes('isValidPermissionId'), 'Must provide isValidPermissionId helper');
    assert.ok(content.includes('isMutation'), 'Must provide isMutation helper');
    assert.ok(content.includes('isHighRisk'), 'Must provide isHighRisk helper');
  });

  it('Suite 2: SupportRolePermissionRegistry Matrix, Roles & Auditor Zero-Mutation Invariant', () => {
    assert.strictEqual(fs.existsSync(registryClassPath), true, 'SupportRolePermissionRegistry.java must exist');
    const content = fs.readFileSync(registryClassPath, 'utf8');

    // All 5 canonical roles mapped
    assert.ok(content.includes('SupportRole.SUPPORT_AGENT'), 'Must map SUPPORT_AGENT');
    assert.ok(content.includes('SupportRole.SUPPORT_SPECIALIST'), 'Must map SUPPORT_SPECIALIST');
    assert.ok(content.includes('SupportRole.SUPPORT_MANAGER'), 'Must map SUPPORT_MANAGER');
    assert.ok(content.includes('SupportRole.SUPPORT_ADMIN'), 'Must map SUPPORT_ADMIN');
    assert.ok(content.includes('SupportRole.SUPPORT_AUDITOR'), 'Must map SUPPORT_AUDITOR');

    // Auditor must only have read permissions
    assert.ok(content.includes('auditorPerms = EnumSet.of'), 'Auditor must have explicit EnumSet');
    assert.strictEqual(content.includes('TICKET_CREATE'), true);
    // Ensure Auditor set doesn't include mutation permissions
    const auditorSection = content.substring(content.indexOf('SUPPORT_AUDITOR'), content.indexOf('ROLE_PERMISSIONS.put(SupportRole.SUPPORT_AUDITOR'));
    assert.strictEqual(auditorSection.includes('TICKET_CREATE'), false, 'Auditor must not have TICKET_CREATE');
    assert.strictEqual(auditorSection.includes('TICKET_UPDATE'), false, 'Auditor must not have TICKET_UPDATE');
    assert.strictEqual(auditorSection.includes('TICKET_CLOSE'), false, 'Auditor must not have TICKET_CLOSE');
    assert.strictEqual(auditorSection.includes('CONVERSATION_REPLY'), false, 'Auditor must not have CONVERSATION_REPLY');
    assert.strictEqual(auditorSection.includes('IDENTITY_MANAGE'), false, 'Auditor must not have IDENTITY_MANAGE');
  });

  it('Suite 3: SupportAuthorizationServiceImpl Integration & Fail-Closed Guardrails', () => {
    assert.strictEqual(fs.existsSync(serviceImplPath), true, 'SupportAuthorizationServiceImpl.java must exist');
    const content = fs.readFileSync(serviceImplPath, 'utf8');

    assert.ok(content.includes('SupportRolePermissionRegistry.roleHasPermission'), 'Service must delegate to SupportRolePermissionRegistry.roleHasPermission');
    assert.ok(content.includes('SupportRolePermissionRegistry.isPermissionRegistered'), 'Service must check SupportRolePermissionRegistry.isPermissionRegistered');
    assert.ok(content.includes('isPermissionKnown'), 'Service must enforce fail-closed check on unknown permissions');
    assert.ok(content.includes('DENY_BY_DEFAULT'), 'Service must enforce DENY_BY_DEFAULT');
  });

  it('Suite 4: Database Schema Parity for Support Authorization Tables', () => {
    assert.strictEqual(fs.existsSync(schemaSqlPath), true, 'schema.sql must exist');
    const schema = fs.readFileSync(schemaSqlPath, 'utf8');

    assert.ok(schema.includes('CREATE TABLE IF NOT EXISTS support_role_permissions'), 'schema.sql must contain support_role_permissions');
    assert.ok(schema.includes('CREATE TABLE IF NOT EXISTS support_permissions'), 'schema.sql must contain support_permissions');
    assert.ok(schema.includes('CREATE TABLE IF NOT EXISTS support_access_denials'), 'schema.sql must contain support_access_denials');
    assert.ok(schema.includes('^^^'), 'schema.sql must use ^^^ statement delimiter');
  });

  it('Suite 5: Module 17 Policy Registry Backward Compatibility', () => {
    assert.strictEqual(fs.existsSync(jsonRegistryPath), true, 'Policy registry JSON must exist');
    const registry = JSON.parse(fs.readFileSync(jsonRegistryPath, 'utf8'));

    assert.strictEqual(registry.summary.totalPermissions, 18, 'Legacy registry must retain exactly 18 baseline permissions for backward compatibility');
    assert.strictEqual(registry.permissions.length, 18, 'Legacy permissions array must retain 18 items');
    assert.strictEqual(registry.policyModel.defaultDecision, 'DENY_BY_DEFAULT', 'Must retain DENY_BY_DEFAULT');
  });

  it('Suite 6: JUnit Test Suite Coverage Verification', () => {
    assert.strictEqual(fs.existsSync(testSuitePath), true, 'SupportPermissionMappingTest.java must exist');
    const testContent = fs.readFileSync(testSuitePath, 'utf8');

    assert.ok(testContent.includes('testPermissionCatalogNamingAndProperties'), 'Must test catalog naming and properties');
    assert.ok(testContent.includes('testRolePermissionCardinality'), 'Must test role permission cardinality');
    assert.ok(testContent.includes('testRoleHierarchyInheritance'), 'Must test role hierarchy inheritance');
    assert.ok(testContent.includes('testAuditorStrictReadOnlyBoundary'), 'Must test auditor read-only boundary');
    assert.ok(testContent.includes('testNegativeAuthorizationBoundaries'), 'Must test negative authorization boundaries');
    assert.ok(testContent.includes('testServiceIntegrationWithCanonicalPermissions'), 'Must test service integration');
  });
});

