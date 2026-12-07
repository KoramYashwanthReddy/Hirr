import assert from 'node:assert/strict';
import { test } from 'node:test';
import { getRoleRoutePolicy } from '../src/app/role-route-policy.ts';
import { resolveRoleRouteAccess } from '../src/app/route-access.ts';

const system = getRoleRoutePolicy('/system-admin');
const recruiter = getRoleRoutePolicy('/app/recruiter');
assert.ok(system && recruiter);

function reader(responses) {
  const calls = [];
  return {
    calls,
    read: async path => {
      calls.push(path);
      return responses[path];
    },
  };
}

test('missing session never calls identity endpoints', async () => {
  const api = reader({});
  assert.deepEqual(await resolveRoleRouteAccess(system, false, api.read), { state: 'unauthenticated' });
  assert.deepEqual(api.calls, []);
});

test('global route accepts the verified role and rejects a forged cached role', async () => {
  const allowed = reader({ '/api/auth/me': { status: 200, data: { role: 'SYSTEM_ADMIN', active: true } } });
  assert.deepEqual(await resolveRoleRouteAccess(system, true, allowed.read), { state: 'allowed', role: 'SYSTEM_ADMIN' });
  const denied = reader({ '/api/auth/me': { status: 200, data: { role: 'USER', active: true } } });
  assert.deepEqual(await resolveRoleRouteAccess(system, true, denied.read), { state: 'forbidden' });
});

test('company route requires active server context and the matching company role', async () => {
  const responses = {
    '/api/auth/me': { status: 200, data: { role: 'USER', active: true } },
    '/api/company/active-context': { status: 200, data: { companyId: 17, role: 'RECRUITER', membershipStatus: 'ACTIVE' } },
  };
  const api = reader(responses);
  assert.deepEqual(await resolveRoleRouteAccess(recruiter, true, api.read), { state: 'allowed', role: 'RECRUITER' });
  assert.deepEqual(api.calls, ['/api/auth/me', '/api/company/active-context']);
  responses['/api/company/active-context'].data.membershipStatus = 'SUSPENDED';
  assert.deepEqual(await resolveRoleRouteAccess(recruiter, true, api.read), { state: 'forbidden' });
  responses['/api/company/active-context'].data.membershipStatus = 'ACTIVE';
  responses['/api/company/active-context'].data.role = 'INTERVIEWER';
  assert.deepEqual(await resolveRoleRouteAccess(recruiter, true, api.read), { state: 'forbidden' });
});

test('revoked, inactive, and unavailable identity responses fail closed', async () => {
  for (const [response, state] of [
    [{ status: 401 }, 'unauthenticated'],
    [{ status: 403 }, 'forbidden'],
    [{ status: 500 }, 'unavailable'],
    [{ status: 200, data: { role: 'SYSTEM_ADMIN', active: false } }, 'forbidden'],
    [{ status: 200, data: { role: 'SYSTEM_ADMIN' } }, 'forbidden'],
  ]) {
    const api = reader({ '/api/auth/me': response });
    assert.equal((await resolveRoleRouteAccess(system, true, api.read)).state, state);
  }
});
