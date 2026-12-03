import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const projectRoot = process.cwd().endsWith('frontend') ? path.resolve(process.cwd(), '..') : process.cwd();
const frontendDir = path.join(projectRoot, 'frontend');
const sysAdminDir = path.join(frontendDir, 'src', 'features', 'roles', 'system-roles', 'system-admin');
const commonSecDir = path.join(frontendDir, 'src', 'features', 'roles', 'system-roles', 'common', 'pages', 'security');

test('1. Module 40 enforcement React files exist and obey complexity limits', () => {
  const pageFile = path.join(commonSecDir, 'SystemAdminDistributedEnforcementPage.tsx');
  assert.ok(fs.existsSync(pageFile), 'SystemAdminDistributedEnforcementPage.tsx must exist');
  const pageLines = fs.readFileSync(pageFile, 'utf8').split('\n').length;
  assert.ok(pageLines <= 80, `Page must be <= 80 lines (actual ${pageLines})`);

  const tsxFiles = [
    path.join(sysAdminDir, 'sections', 'security', 'EnforcementWorkspaceSection.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'enforcement', 'EnforcementSummaryCards.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'enforcement', 'DomainAdapterRegistryPanel.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'enforcement', 'EnforcementPointMatrixPanel.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'enforcement', 'PolicyDistributionPanel.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'enforcement', 'EnforcementModeGovernancePanel.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'enforcement', 'ShadowParityDiscrepancyPanel.tsx'),
    path.join(sysAdminDir, 'components', 'security', 'enforcement', 'Phase08ReadinessPanel.tsx'),
  ];
  for (const file of tsxFiles) {
    assert.ok(fs.existsSync(file), `Component must exist: ${file}`);
    const lines = fs.readFileSync(file, 'utf8').split('\n').length;
    assert.ok(lines <= 250, `${file} exceeds 250 lines (${lines})`);
  }

  const tsFiles = [
    path.join(sysAdminDir, 'api', 'enforcement.api.ts'),
    path.join(sysAdminDir, 'hooks', 'useEnforcementWorkspace.ts'),
  ];
  for (const file of tsFiles) {
    assert.ok(fs.existsSync(file), `TS file must exist: ${file}`);
    const lines = fs.readFileSync(file, 'utf8').split('\n').length;
    assert.ok(lines <= 150, `${file} exceeds 150 lines (${lines})`);
  }
});

test('2. Routes and sidebar integrate Module 40 across system/security/audit/compliance admin', () => {
  const routesSrc = fs.readFileSync(path.join(frontendDir, 'src', 'app', 'routes.tsx'), 'utf8');
  assert.ok(routesSrc.includes('/system-admin/security/distributed-enforcement'));
  assert.ok(routesSrc.includes('/system-admin/security/domain-adapters'));
  assert.ok(routesSrc.includes('/system-admin/security/policy-distribution'));
  assert.ok(routesSrc.includes('/system-admin/security/decision-parity'));
  assert.ok(routesSrc.includes('/system-admin/security/discrepancies'));
  assert.ok(routesSrc.includes('/system-admin/security/phase-08-readiness'));
  assert.ok(routesSrc.includes('/security-admin/enforcement'));
  assert.ok(routesSrc.includes('/audit-admin/enforcement'));
  assert.ok(routesSrc.includes('/compliance-admin/enforcement'));

  const sidebarSrc = fs.readFileSync(
    path.join(frontendDir, 'src', 'features', 'roles', 'system-roles', 'data', 'admin-sidebar.data.ts'),
    'utf8',
  );
  assert.ok(sidebarSrc.includes('/system-admin/security/distributed-enforcement'));
});

test('3. Security and reliability guarantees in frontend enforcement code', () => {
  const apiSrc = fs.readFileSync(path.join(sysAdminDir, 'api', 'enforcement.api.ts'), 'utf8');
  assert.ok(apiSrc.includes('X-Company-ID'), 'Tenant header must be attached for tenant-scoped queries');
  assert.ok(apiSrc.includes('X-Correlation-ID'), 'Correlation ID header must be attached');

  const hookSrc = fs.readFileSync(path.join(sysAdminDir, 'hooks', 'useEnforcementWorkspace.ts'), 'utf8');
  assert.ok(hookSrc.includes('AbortController'), 'Stale requests must be cancelled via AbortController');
  assert.ok(hookSrc.includes('permissionDenied'), '403 permission-denied UI state must be supported');

  const paritySrc = fs.readFileSync(
    path.join(sysAdminDir, 'components', 'security', 'enforcement', 'ShadowParityDiscrepancyPanel.tsx'),
    'utf8',
  );
  assert.ok(paritySrc.includes('NON-AUTHORITATIVE SHADOW'), 'Shadow evaluations must be explicitly labeled non-authoritative');
});
