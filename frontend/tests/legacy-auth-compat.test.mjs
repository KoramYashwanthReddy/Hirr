import test from 'node:test';
import assert from 'node:assert/strict';

const values = new Map();
// Keep Node's built-in auth BroadcastChannel from holding the isolated test process open.
global.BroadcastChannel = undefined;
global.localStorage = {
  getItem: (key) => values.get(key) ?? null,
  setItem: (key, value) => values.set(key, String(value)),
  removeItem: (key) => values.delete(key),
};
global.sessionStorage = {
  getItem: (key) => values.get(key) ?? null,
  setItem: (key, value) => values.set(key, String(value)),
  removeItem: (key) => values.delete(key),
};

const { authAdapter } = await import('../js/api/adapters/auth.adapter.js');
const { storage } = await import('../js/core/storage.js');

test('legacy auth adapter uses gateway social OAuth and trusted-device contracts', async () => {
  const calls = [];
  const previousFetch = global.fetch;
  global.fetch = async (url, options = {}) => {
    calls.push({ url, options });
    const data = String(url).includes('/handoff')
      ? { intent: 'LOGIN', authentication: { accessToken: 'short-lived-access', refreshToken: 'must-not-persist', user: { id: 42, role: 'USER' } } }
      : { authUrl: 'https://idp.example/authorize' };
    return new Response(JSON.stringify({ success: true, data }), {
      status: 200,
      headers: { 'Content-Type': 'application/json' },
    });
  };

  try {
    const oauth = await authAdapter.startOAuth('GOOGLE');
    await authAdapter.consumeOAuthHandoff('APPLE');
    await authAdapter.handleOAuthCallback('GOOGLE', 'provider-code', 'state-value');
    await authAdapter.getDeviceInfo();
    await authAdapter.updateDeviceTrust(true);
    await authAdapter.getTrustedDevices();
    await authAdapter.revokeTrustedDevice(7);

    assert.equal(oauth.data.authUrl, 'https://idp.example/authorize');
    assert.equal(calls[0].url, '/api/auth/oauth/GOOGLE/url');
    assert.equal(calls[1].url, '/api/auth/oauth/APPLE/handoff');
    assert.equal(calls[1].options.method, 'POST');
    assert.equal(storage.getToken(), 'short-lived-access');
    assert.equal(values.has('hyrr_refresh_token'), false);
    assert.match(calls[2].url, /^\/api\/auth\/oauth\/GOOGLE\/callback\?code=provider-code&state=state-value$/);
    assert.equal(calls[3].url, '/api/auth/device-info');
    assert.equal(calls[4].url, '/api/auth/device-trust/trust');
    assert.deepEqual(JSON.parse(calls[4].options.body), { trustChoice: 'TRUST', rememberDays: 30 });
    assert.equal(calls[5].url, '/api/auth/trusted-devices');
    assert.equal(calls[6].url, '/api/auth/trusted-devices/7');
  } finally {
    global.fetch = previousFetch;
  }
});
