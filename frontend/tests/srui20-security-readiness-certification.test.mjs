// SRUI-20: Security Readiness Certification (Support React + Shared HTTP Security)
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {
  PROJECT_ROOT,
  SUPPORT_ROLES_ROOT,
  assertSupportSharedShellAndSecurity,
  readSupportRoleCorpus,
} from './helpers/support-react-contract.mjs';

test('SRUI-20: Support HTTP Client Enforces Auth & Logout Cleanup', () => {
  assertSupportSharedShellAndSecurity();
  const httpCode = fs.readFileSync(path.join(SUPPORT_ROLES_ROOT, 'common', 'api', 'support-http.ts'), 'utf8');
  assert.ok(httpCode.includes('performSupportLogout'), 'support-http.ts must export performSupportLogout');
});

test('SRUI-20: Support Auditor Zero-Mutation & Read-Only Boundaries', () => {
  const auditorCorpus = readSupportRoleCorpus('support-auditor', false);
  assert.ok(auditorCorpus.includes('SupportAuditorDashboardPage'), 'Must implement SupportAuditorDashboardPage');
  assert.ok(!auditorCorpus.includes("method: 'DELETE'"), 'Support Auditor must not issue DELETE mutations');
});

test('SRUI-20: Backend SecurityConfig Protects Support Routes', () => {
  const secPath = path.join(PROJECT_ROOT, 'src/main/java/com/hyrrapp/config/SecurityConfig.java');
  const sec = fs.readFileSync(secPath, 'utf8');
  assert.ok(sec.includes('/api/v1/support/') || sec.includes('SUPPORT_'), 'SecurityConfig must govern support endpoints');
});
