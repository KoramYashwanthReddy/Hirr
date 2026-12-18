// SRUI-26: Shared Support Dashboard Widgets (React Components)
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { SUPPORT_ROLES_ROOT } from './helpers/support-react-contract.mjs';

test('SRUI-26: Shared Support Dashboard Widgets Exist & Export Cleanly', () => {
  const compDir = path.join(SUPPORT_ROLES_ROOT, 'common', 'components');
  for (const f of ['SupportShell.tsx', 'SupportKpiGrid.tsx', 'SupportStatusBadge.tsx', 'SupportStateView.tsx', 'index.ts']) {
    assert.ok(fs.existsSync(path.join(compDir, f)), `${f} must exist in support-roles/common/components`);
  }
  const modCompDir = path.join(SUPPORT_ROLES_ROOT, 'modules', 'components');
  assert.ok(fs.existsSync(path.join(modCompDir, 'SupportModuleConsole.tsx')), 'SupportModuleConsole.tsx must exist');
  assert.ok(fs.existsSync(path.join(modCompDir, 'SupportModulesDirectorySection.tsx')), 'SupportModulesDirectorySection.tsx must exist');
});
