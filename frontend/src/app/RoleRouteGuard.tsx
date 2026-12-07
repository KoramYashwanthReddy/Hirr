import React, { useEffect, useState } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { authFetch, getBrowserAccessToken, refreshBrowserSession, setVerifiedBrowserRole } from '../core/auth/session';
import { getRoleRoutePolicy } from './role-route-policy';
import { resolveRoleRouteAccess, type AccessDecision } from './route-access';

type State = 'checking' | AccessDecision['state'];

async function readIdentity(path: string, signal: AbortSignal): Promise<{ status: number; data: unknown }> {
  const response = await authFetch(path, { signal, headers: { Accept: 'application/json' } });
  const body = response.ok ? await response.json().catch(() => null) : null;
  return { status: response.status, data: body?.data };
}

export const RoleRouteGuard: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const location = useLocation();
  const policy = getRoleRoutePolicy(location.pathname);
  const [result, setResult] = useState<{ path: string; state: State }>({ path: '', state: 'checking' });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    if (!policy) return;
    const recheck = () => setAttempt(value => value + 1);
    const onVisible = () => { if (document.visibilityState === 'visible') recheck(); };
    window.addEventListener('focus', recheck);
    window.addEventListener('hirr:auth:session-expired', recheck);
    document.addEventListener('visibilitychange', onVisible);
    return () => {
      window.removeEventListener('focus', recheck);
      window.removeEventListener('hirr:auth:session-expired', recheck);
      document.removeEventListener('visibilitychange', onVisible);
    };
  }, [policy]);

  useEffect(() => {
    if (!policy) return;
    const path = location.pathname;
    const controller = new AbortController();
    let active = true;
    const timeout = window.setTimeout(() => controller.abort(), 10000);
    setVerifiedBrowserRole(null);
    setResult({ path, state: 'checking' });

    (async () => {
      const token = getBrowserAccessToken() || await refreshBrowserSession();
      if (controller.signal.aborted) return { state: 'unavailable' } as AccessDecision;
      return resolveRoleRouteAccess(policy, Boolean(token), path => readIdentity(path, controller.signal));
    })().then(decision => {
      if (active) {
        setVerifiedBrowserRole(decision.role || null);
        setResult({ path, state: decision.state });
      }
    }).catch(() => {
      if (active) setResult({ path, state: 'unavailable' });
    }).finally(() => window.clearTimeout(timeout));
    return () => { active = false; controller.abort(); window.clearTimeout(timeout); };
  }, [location.pathname, policy, attempt]);

  if (!policy) return <>{children}</>;
  const state = result.path === location.pathname ? result.state : 'checking';
  if (state === 'allowed') return <>{children}</>;
  if (state === 'unauthenticated') return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  if (state === 'forbidden') return <Navigate to="/403" replace />;
  if (state === 'unavailable') return (
    <main id="main-content" role="alert" className="mx-auto max-w-lg p-8 text-center">
      <h1 className="text-xl font-semibold">Unable to verify access</h1>
      <p className="mt-2">Your workspace access could not be checked. Please try again.</p>
      <button type="button" className="mt-4 rounded bg-blue-700 px-4 py-2 text-white focus-visible:outline-2" onClick={() => setAttempt(value => value + 1)}>Retry</button>
    </main>
  );
  return <main id="main-content" aria-busy="true" aria-live="polite" className="p-8">Checking workspace access…</main>;
};
