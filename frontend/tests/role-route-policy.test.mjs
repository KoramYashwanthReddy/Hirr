import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { getRoleRoutePolicy, roleRouteAllowed } from '../src/app/role-route-policy.ts';

const routes = readFileSync(new URL('../src/app/routes.tsx', import.meta.url), 'utf8');
const rolePrefixes = new Set([
  'system-admin', 'super-admin', 'security-admin', 'audit-admin', 'compliance-admin',
  'finance-admin', 'billing-admin', 'billing-operations', 'refund-disputes',
  'revenue-tax', 'credits-entitlement', 'support-agent', 'support-specialist',
  'support-lead', 'support-team-lead', 'support-manager', 'support-admin',
  'support-auditor', 'support-quality-auditor', 'technical-support-specialist',
  'billing-support-specialist', 'trust-safety-specialist', 'escalation-manager',
  'customer-success-manager', 'company-owner', 'company-admin', 'recruiter',
  'hiring-manager', 'interviewer',
]);

test('every declared role route and /app alias has a guard policy', () => {
  const paths = [...routes.matchAll(/<Route path="([^"]+)"/g)].map(match => match[1]);
  for (const path of paths) {
    const segments = path.split('/').filter(Boolean);
    const prefix = segments[0] === 'app' ? segments[1] : segments[0];
    if (rolePrefixes.has(prefix)) assert.ok(getRoleRoutePolicy(path), path);
  }
  for (const prefix of rolePrefixes) {
    assert.ok(paths.some(path => path.startsWith(`/${prefix}`) || path.startsWith(`/app/${prefix}`)), prefix);
  }
});

test('route matches exact segment and leaves public auth pages open', () => {
  assert.equal(getRoleRoutePolicy('/system-administrator'), null);
  assert.equal(getRoleRoutePolicy('/admin/login'), null);
  assert.equal(getRoleRoutePolicy('/app/welcome'), null);
  assert.equal(getRoleRoutePolicy('/company-owner/access-governance')?.scope, 'company');
  assert.equal(getRoleRoutePolicy('/app/support-agent/')?.scope, 'global');
});

test('global and company roles are scoped to their declared workspaces', () => {
  const recruiter = getRoleRoutePolicy('/app/recruiter');
  const security = getRoleRoutePolicy('/security-admin');
  assert.ok(recruiter && security);
  assert.equal(roleRouteAllowed(recruiter, 'RECRUITER'), true);
  assert.equal(roleRouteAllowed(recruiter, 'COMPANY_ADMIN'), false);
  assert.equal(roleRouteAllowed(security, 'SECURITY_ADMIN'), true);
  assert.equal(roleRouteAllowed(security, 'USER'), false);
  assert.equal(roleRouteAllowed(security, null), false);
});
