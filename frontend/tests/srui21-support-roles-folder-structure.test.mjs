// SRUI-21: Complete Support Role React Folder & File Structure Verification
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {
  SUPPORT_ROLE_MAP,
  SUPPORT_ROLES_ROOT,
  assertSupportRoleWorkspace,
  assertSupportRoutesRegistered,
} from './helpers/support-react-contract.mjs';

test('SRUI-21: All Approved Support Roles Have Canonical React Feature Folders', () => {
  for (const roleKey of Object.keys(SUPPORT_ROLE_MAP)) {
    assertSupportRoleWorkspace(roleKey);
  }
});

test('SRUI-21: Shared Support Common & Modules Directories Exist', () => {
  assert.ok(fs.existsSync(path.join(SUPPORT_ROLES_ROOT, 'common', 'index.ts')), 'common/index.ts must exist');
  assert.ok(fs.existsSync(path.join(SUPPORT_ROLES_ROOT, 'modules', 'index.ts')), 'modules/index.ts must exist');
});

test('SRUI-21: All Support Roles Are Registered in React Router & Auth Map', () => {
  assertSupportRoutesRegistered(Object.keys(SUPPORT_ROLE_MAP));
});
