// SRUI-18: Permission Navigation Dashboards (React Router + SupportShell + Auth Map)
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {
  PROJECT_ROOT,
  SUPPORT_ROLE_MAP,
  SUPPORT_ROLES_ROOT,
  assertSupportRoutesRegistered,
  assertSupportSharedShellAndSecurity,
} from './helpers/support-react-contract.mjs';

test('SRUI-18: All Support Role Routes Registered in routes.tsx and auth.data.ts', () => {
  assertSupportRoutesRegistered(Object.keys(SUPPORT_ROLE_MAP));
});

test('SRUI-18: SupportShell Enforces Role-Based Navigation Filtering & Fail-Closed Guard', () => {
  assertSupportSharedShellAndSecurity();
  const shell = fs.readFileSync(path.join(SUPPORT_ROLES_ROOT, 'common', 'components', 'SupportShell.tsx'), 'utf8');
  assert.ok(shell.includes('requiredRoles'), 'SupportShell must support requiredRoles guard');
  assert.ok(shell.includes('visibleNav'), 'SupportShell must filter visibleNav by currentRole');
  const navData = fs.readFileSync(path.join(SUPPORT_ROLES_ROOT, 'common', 'data', 'support-nav.data.ts'), 'utf8');
  assert.ok(navData.includes('SUPPORT_NAV_ROUTES'), 'support-nav.data.ts must export SUPPORT_NAV_ROUTES');
});
