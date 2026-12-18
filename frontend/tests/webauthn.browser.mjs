// Run separately with Playwright and esbuild installed. All requests are intercepted.
import { chromium } from 'playwright';
import { build } from 'esbuild';
import { randomBytes } from 'node:crypto';
import assert from 'node:assert/strict';
import { fileURLToPath } from 'node:url';

const bundle = await build({
  entryPoints: [fileURLToPath(new URL('../src/features/auth/api/passkeys.ts', import.meta.url))],
  bundle: true, write: false, format: 'iife', globalName: 'keys',
});
const browser = await chromium.launch({ channel: process.env.BROWSER_CHANNEL || undefined, headless: true });
try {
  const page = await browser.newPage();
  const client = await page.context().newCDPSession(page);
  await client.send('WebAuthn.enable');
  await client.send('WebAuthn.addVirtualAuthenticator', { options: {
    protocol: 'ctap2', transport: 'usb', hasResidentKey: false, hasUserVerification: true,
    isUserVerified: true, automaticPresenceSimulation: true,
  } });
  let credentialId;
  const submissions = [];
  const nonce = () => randomBytes(32).toString('base64url');
  await page.route('**/*', async route => {
    const path = new URL(route.request().url()).pathname;
    if (path === '/') return route.fulfill({ contentType: 'text/html', body: '<title>Passkeys</title>' });
    const body = route.request().postDataJSON();
    let data;
    if (path.endsWith('/options')) {
      const publicKey = path.includes('/authenticators/') ? {
        rp: { id: 'example.test', name: 'Test' },
        user: { name: 'test', displayName: 'Test', id: nonce() },
        pubKeyCredParams: [{ type: 'public-key', alg: -7 }],
        authenticatorSelection: { userVerification: 'required', residentKey: 'preferred' },
      } : {
        rpId: 'example.test', userVerification: 'required',
        allowCredentials: [{ id: credentialId, type: 'public-key' }],
      };
      data = { id: nonce(), publicKey: { ...publicKey, challenge: nonce(), timeout: 10000 } };
    } else if (path.endsWith('/verify')) {
      submissions.push(body);
      credentialId ||= body.credential.rawId;
    } else return route.abort();
    return route.fulfill({ json: { success: true, data } });
  });
  await page.goto('https://login.example.test/');
  await page.addScriptTag({ content: bundle.outputFiles[0].text });
  await page.evaluate(() => window.keys.enrollPasskey('fixture', {}));
  await page.evaluate(() => window.keys.loginPasskey('test-session'));
  assert.equal(submissions.length, 2);
  assert.ok(submissions[0].credential.response.attestationObject);
  assert.equal(submissions[1].credential.rawId, credentialId);
  assert.equal(submissions[1].tempToken, 'test-session');
  assert.ok(submissions[1].credential.response.signature);
  assert.equal(Buffer.from(submissions[1].credential.response.authenticatorData, 'base64url')[32] & 5, 5);
  console.log('Virtual USB key registration and assertion passed.');
} finally {
  await browser.close();
}
