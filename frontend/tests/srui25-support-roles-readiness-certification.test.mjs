// SRUI-25: Support Roles Readiness Certification (React Surface)
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  SUPPORT_ROLE_MAP,
  assertSupportRoleWorkspace,
  assertSupportRoutesRegistered,
  assertSupportSharedShellAndSecurity,
} from './helpers/support-react-contract.mjs';

test('SRUI-25: All Support Roles Pass React Readiness Certification', () => {
  assertSupportSharedShellAndSecurity();
  for (const key of Object.keys(SUPPORT_ROLE_MAP)) {
    assertSupportRoleWorkspace(key);
  }
  assertSupportRoutesRegistered(Object.keys(SUPPORT_ROLE_MAP));
});
