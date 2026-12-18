import React, { useEffect, useState } from 'react';
import { authApi } from '../api/auth.api';

import { enrollPasskey, stepUp } from '../api/passkeys';

type Factor = { credentialRef: string; factorType: string; displayName: string; status: string };

export const AuthenticatorManagementPanel: React.FC = () => {
  const [factors, setFactors] = useState<Factor[]>([]);
  const [password, setPassword] = useState('');
  const [code, setCode] = useState('');
  const [secret, setSecret] = useState('');
  const [recoveryCodes, setRecoveryCodes] = useState<string[]>([]);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  const [current, setCurrent] = useState('');
  const active = factors.filter(f => f.status === 'ACTIVE');
  const key = active.some(f => f.factorType === 'WEBAUTHN');
  const [replacement, setReplacement] = useState('');
  const proof = (action: string) => {
    if (replacement && (action === 'register' || action === 'totp')) {
      setReplacement('');
      return { recoveryCode: replacement.trim() };
    }
    return stepUp(action, key, current);
  };
  const change = async (ref?: string) => {
    setBusy(true); setMessage(''); setRecoveryCodes([]);
    try {
      if (ref) {
        const result = await authApi.removeFactor(ref, password, await proof('remove:' + ref));
        if (!result.success) throw new Error(result.message || 'Removal failed.');
      } else await enrollPasskey(password, await proof('register'));
      setPassword(''); setSecret(''); setMessage('Security settings changed. Sign in again.');
    } catch (error) { setMessage(error instanceof Error ? error.message : 'Security change failed.'); }
    finally { setBusy(false); setCurrent(''); }
  };

  const refresh = async () => {
    const response = await authApi.getAuthenticators();
    if (response.success) setFactors(response.data || []);
    else setMessage(response.message || 'Settings unavailable.');
  };
  useEffect(() => { void refresh().catch(() => setMessage('Could not load settings. Reload to retry.')); }, []);

  const start = async () => {
    setBusy(true); setMessage('');
    try {
      const response = await authApi.beginTotpEnrollment(password, 'Authenticator app', await proof('totp'));
      if (!response.success || !response.data) throw new Error(response.message || 'Could not start enrollment.');
      setSecret(response.data.secret); setPassword(''); setMessage('Scan or enter this setup key in your authenticator app.');
    } catch (error) { setMessage(error instanceof Error ? error.message : 'Could not start enrollment.'); }
    finally { setBusy(false); }
  };
  const confirm = async () => {
    setBusy(true); setMessage('');
    try {
      const response = await authApi.confirmTotpEnrollment(code);
      if (!response.success) throw new Error(response.message || 'Code was not accepted.');
      setSecret(''); setCode(''); setMessage('Authenticator enabled. Sign in again to create recovery codes.');
    } catch (error) { setMessage(error instanceof Error ? error.message : 'Code was not accepted.'); }
    finally { setBusy(false); }
  };
  const generateRecovery = async () => {
    setBusy(true); setMessage('');
    try {
      const response = await authApi.regenerateRecoveryCodes(password, await proof('codes'));
      if (!response.success || !response.data) throw new Error(response.message || 'Could not generate recovery codes.');
      setRecoveryCodes(response.data); setPassword(''); setMessage('Codes are shown once. Store them in a secure password manager.');
    } catch (error) { setMessage(error instanceof Error ? error.message : 'Could not generate recovery codes.'); }
    finally { setBusy(false); }
  };

  return <section aria-labelledby="authenticator-management-title" className="mt-6 border-t border-slate-100 pt-5">
    <h4 id="authenticator-management-title" className="text-sm font-bold text-slate-900">Passkeys, authenticator apps and recovery</h4>
    <p className="mt-1 text-xs text-slate-600">Email OTP remains a separate recovery step; it is not phishing-resistant MFA.</p>
    <ul className="my-3 space-y-1 text-xs">{factors.map((factor) => <li key={factor.credentialRef}>{factor.displayName} · {factor.factorType} · {factor.status} · {factor.credentialRef.slice(0, 8)}
      <button type="button" className="ml-2 underline" disabled={busy || !password} onClick={() => void change(factor.credentialRef)}>Remove</button></li>)}</ul>
    <label className="sr-only" htmlFor="factor-current-password">Current password</label>
    <input id="factor-current-password" type="password" autoComplete="current-password" value={password} onChange={(event) => setPassword(event.target.value)} placeholder="Current password" className="mr-2 rounded-lg border px-3 py-2 text-sm" />
    <button type="button" disabled={busy || !password} onClick={() => void start()} className="rounded-lg bg-blue-600 px-3 py-2 text-xs font-semibold text-white disabled:opacity-50">Add TOTP app</button>
    <button type="button" disabled={busy || !password} onClick={() => void generateRecovery()} className="ml-2 rounded-lg border px-3 py-2 text-xs font-semibold disabled:opacity-50">Regenerate recovery codes</button>
    {active.length > 0 && <details className="my-3 text-sm"><summary>Lost your authenticator?</summary>
      <p>Use another unused recovery code to add a replacement, then remove the lost key. If your organization requires MFA, contact its security administrator.</p>
      <label>Unused recovery code <input type="password" autoComplete="off" maxLength={64}
        className="rounded border p-2" value={replacement} onChange={e => setReplacement(e.target.value)} /></label>
    </details>}
    {!key && active.length > 0 && <label className="block my-3 text-sm">Current authenticator code
      <input className="ml-2 border rounded p-2" autoComplete="one-time-code" inputMode="numeric" maxLength={6}
        value={current} onChange={e => setCurrent(e.target.value)} /></label>}
    <button type="button" onClick={() => void change()} disabled={busy || !password}
      className="mt-3 block rounded-lg bg-blue-700 px-4 py-2 text-sm text-white disabled:opacity-50">Add passkey or security key</button>
    {secret && <div className="mt-3 space-y-2"><p className="break-all rounded-lg bg-slate-50 p-3 font-mono text-xs">{secret}</p><label className="sr-only" htmlFor="factor-enrollment-code">Current authenticator code</label><input id="factor-enrollment-code" inputMode="numeric" autoComplete="one-time-code" maxLength={6} value={code} onChange={(event) => setCode(event.target.value.replace(/\D/g, '').slice(0, 6))} className="rounded-lg border px-3 py-2 text-sm" /><button type="button" disabled={busy || !/^\d{6}$/.test(code)} onClick={() => void confirm()} className="ml-2 rounded-lg bg-emerald-600 px-3 py-2 text-xs font-semibold text-white disabled:opacity-50">Verify authenticator</button></div>}
    {recoveryCodes.length > 0 && <pre className="mt-3 whitespace-pre-wrap rounded-lg bg-amber-50 p-3 font-mono text-xs">{recoveryCodes.join('\n')}</pre>}
    {message && <p role="status" className="mt-2 text-xs text-slate-700">{message}</p>}
  </section>;
};
