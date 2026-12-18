import React, { useEffect, useState } from 'react';
import { authApi } from '../../../../../../auth/api/auth.api';

type Factor = { credentialRef: string; factorType: string; displayName: string; status: string };

export const AuthenticatorManagementPanel: React.FC = () => {
  const [factors, setFactors] = useState<Factor[]>([]);
  const [password, setPassword] = useState('');
  const [code, setCode] = useState('');
  const [secret, setSecret] = useState('');
  const [recoveryCodes, setRecoveryCodes] = useState<string[]>([]);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  const refresh = async () => {
    const response = await authApi.getAuthenticators();
    if (response.success) setFactors(response.data || []);
  };
  useEffect(() => { void refresh(); }, []);

  const start = async () => {
    setBusy(true); setMessage('');
    try {
      const response = await authApi.beginTotpEnrollment(password);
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
      setSecret(''); setCode(''); await refresh(); setMessage('Authenticator enabled. Generate and safely store recovery codes.');
    } catch (error) { setMessage(error instanceof Error ? error.message : 'Code was not accepted.'); }
    finally { setBusy(false); }
  };
  const generateRecovery = async () => {
    setBusy(true); setMessage('');
    try {
      const response = await authApi.regenerateRecoveryCodes(password);
      if (!response.success || !response.data) throw new Error(response.message || 'Could not generate recovery codes.');
      setRecoveryCodes(response.data); setPassword(''); setMessage('Codes are shown once. Store them in a secure password manager.');
    } catch (error) { setMessage(error instanceof Error ? error.message : 'Could not generate recovery codes.'); }
    finally { setBusy(false); }
  };

  return <section aria-labelledby="authenticator-management-title" className="mt-6 border-t border-slate-100 pt-5">
    <h4 id="authenticator-management-title" className="text-sm font-bold text-slate-900">Authenticator app and recovery</h4>
    <p className="mt-1 text-xs text-slate-600">Email OTP remains a separate recovery step; it is not phishing-resistant MFA.</p>
    <ul className="my-3 space-y-1 text-xs">{factors.map((factor) => <li key={factor.credentialRef}>{factor.displayName} · {factor.factorType} · {factor.status}</li>)}</ul>
    <label className="sr-only" htmlFor="factor-current-password">Current password</label>
    <input id="factor-current-password" type="password" autoComplete="current-password" value={password} onChange={(event) => setPassword(event.target.value)} placeholder="Current password" className="mr-2 rounded-lg border px-3 py-2 text-sm" />
    <button type="button" disabled={busy || !password} onClick={() => void start()} className="rounded-lg bg-blue-600 px-3 py-2 text-xs font-semibold text-white disabled:opacity-50">Add TOTP app</button>
    <button type="button" disabled={busy || !password} onClick={() => void generateRecovery()} className="ml-2 rounded-lg border px-3 py-2 text-xs font-semibold disabled:opacity-50">Regenerate recovery codes</button>
    {secret && <div className="mt-3 space-y-2"><p className="break-all rounded-lg bg-slate-50 p-3 font-mono text-xs">{secret}</p><label className="sr-only" htmlFor="factor-enrollment-code">Current authenticator code</label><input id="factor-enrollment-code" inputMode="numeric" autoComplete="one-time-code" maxLength={6} value={code} onChange={(event) => setCode(event.target.value.replace(/\D/g, '').slice(0, 6))} className="rounded-lg border px-3 py-2 text-sm" /><button type="button" disabled={busy || !/^\d{6}$/.test(code)} onClick={() => void confirm()} className="ml-2 rounded-lg bg-emerald-600 px-3 py-2 text-xs font-semibold text-white disabled:opacity-50">Verify authenticator</button></div>}
    {recoveryCodes.length > 0 && <pre className="mt-3 whitespace-pre-wrap rounded-lg bg-amber-50 p-3 font-mono text-xs">{recoveryCodes.join('\n')}</pre>}
    {message && <p role="status" className="mt-2 text-xs text-slate-700">{message}</p>}
  </section>;
};
