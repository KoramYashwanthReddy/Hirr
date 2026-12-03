import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd().endsWith('frontend') ? path.resolve(process.cwd(), '..') : process.cwd();
const frontendDir = path.join(projectRoot, 'frontend');
const sysAdminDir = path.join(frontendDir, 'src', 'features', 'roles', 'system-roles', 'system-admin');
const commonSecDir = path.join(frontendDir, 'src', 'features', 'roles', 'system-roles', 'common', 'pages', 'security');

test('1. Roles and permissions React pages, sections, components, hooks, and APIs obey complexity limits', () => {
  const pages = [
    'SystemAdminPermissionsRegistryPage.tsx',
    'SystemAdminRolePermissionsPage.tsx',
    'SystemAdminAccessAssignmentsPage.tsx',
  ];
  for (const page of pages) {
    const file = path.join(commonSecDir, page);
    assert.ok(fs.existsSync(file), `Missing page: ${file}`);
    const lines = fs.readFileSync(file, 'utf8').split('\n').length;
    assert.ok(lines <= 80, `${page} exceeds 80 lines (${lines})`);
  }

  const tsxFiles = [
    path.join(sysAdminDir, 'sections', 'security', 'PermissionsGovernanceSection.tsx'),
    path.join(sysAdminDir, 'sections', 'security', 'RolePermissionsAndHierarchySection.tsx'),
    path.join(sysAdminDir, 'sections', 'security', 'AccessAssignmentsAndEffectiveSection.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'iam', 'IamGovernanceNavStrip.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'iam', 'PermissionsRegistryPanel.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'iam', 'PermissionConstraintsPanel.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'iam', 'RolePermissionMatrixPanel.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'iam', 'RoleHierarchyPanel.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'iam', 'AccessAssignmentsPanel.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'iam', 'EffectivePermissionEvaluatorPanel.tsx'),
  ];
  for (const file of tsxFiles) {
    assert.ok(fs.existsSync(file), `Missing TSX file: ${file}`);
    const lines = fs.readFileSync(file, 'utf8').split('\n').length;
    assert.ok(lines <= 250, `${file} exceeds 250 lines (${lines})`);
  }

  const tsFiles = [
    path.join(sysAdminDir, 'types', 'permissions-governance.types.ts'),
    path.join(sysAdminDir, 'types', 'access-governance.types.ts'),
    path.join(sysAdminDir, 'api', 'permissions-governance.api.ts'),
    path.join(sysAdminDir, 'api', 'access-governance.api.ts'),
    path.join(sysAdminDir, 'hooks', 'usePermissionsGovernance.ts'),
    path.join(sysAdminDir, 'hooks', 'useAccessGovernance.ts'),
    path.join(sysAdminDir, 'hooks', 'useRoleHierarchyActions.ts'),
  ];
  for (const file of tsFiles) {
    assert.ok(fs.existsSync(file), `Missing TS file: ${file}`);
    const lines = fs.readFileSync(file, 'utf8').split('\n').length;
    assert.ok(lines <= 150, `${file} exceeds 150 lines (${lines})`);
  }
});

test('2. System Admin sidebar and router connect all roles and permissions consoles', () => {
  const routesSrc = fs.readFileSync(path.join(frontendDir, 'src', 'app', 'routes.tsx'), 'utf8');
  for (const route of [
    '/system-admin/security/permissions',
    '/system-admin/security/role-permissions',
    '/system-admin/security/access-assignments',
    '/app/system-admin/security/permissions',
    '/app/system-admin/security/role-permissions',
    '/app/system-admin/security/access-assignments',
    '/app/system-admin/security/role-registry',
  ]) {
    assert.ok(routesSrc.includes(route), `Missing route: ${route}`);
  }

  const sidebarSrc = fs.readFileSync(
    path.join(frontendDir, 'src', 'features', 'roles', 'system-roles', 'data', 'admin-sidebar.data.ts'),
    'utf8',
  );
  for (const navPath of [
    '/system-admin/security/permissions',
    '/system-admin/security/role-permissions',
    '/system-admin/security/access-assignments',
    '/system-admin/security/role-registry',
    '/system-admin/security/administrative-roles',
  ]) {
    assert.ok(sidebarSrc.includes(navPath), `Missing System Admin sidebar link: ${navPath}`);
  }
});

test('3. API and hook security invariants are preserved', () => {
  const apiSrc = fs.readFileSync(path.join(sysAdminDir, 'api', 'permissions-governance.api.ts'), 'utf8');
  assert.ok(apiSrc.includes('X-Company-ID'), 'Tenant header must be attached');
  assert.ok(apiSrc.includes('X-Correlation-ID'), 'Correlation ID header must be attached');

  const hookSrc = fs.readFileSync(path.join(sysAdminDir, 'hooks', 'usePermissionsGovernance.ts'), 'utf8');
  assert.ok(hookSrc.includes('AbortController'), 'Stale requests must be aborted');
  assert.ok(hookSrc.includes('permissionDenied'), '403 permissionDenied state must be tracked');

  const panelFiles = [
    'RoleHierarchyPanel.tsx',
    'AccessAssignmentsPanel.tsx',
    'EffectivePermissionEvaluatorPanel.tsx',
  ];
  for (const name of panelFiles) {
    const src = fs.readFileSync(path.join(sysAdminDir, 'components', 'security', 'iam', name), 'utf8');
    for (const forbidden of ['COMPANY:RECRUITER', 'jobs.posting.read', 'tenant-role-hierarchy', 'Governed administrative']) {
      assert.ok(!src.includes(forbidden), `${name} must not hardcode "${forbidden}"`);
    }
  }
});
