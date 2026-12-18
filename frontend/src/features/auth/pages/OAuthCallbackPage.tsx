import React, { useEffect, useState } from 'react';
import { Loader2, AlertCircle, ArrowLeft, ShieldCheck } from 'lucide-react';
import { authApi } from '../api/auth.api';
import { ROLE_REDIRECT_MAP } from '../data/auth.data';
import { AuthHeader } from '../components/AuthHeader';
import { AuthFooter } from '../components/AuthFooter';
import { authStyles } from '../styles/auth.styles';

export const OAuthCallbackPage: React.FC = () => {
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [providerName, setProviderName] = useState<string>('Social Account');

  useEffect(() => {
    const executeCallback = async () => {
      const params = new URLSearchParams(window.location.search);
      const code = params.get('code');
      const state = params.get('state');
      const provider = (params.get('provider') || 'google').toLowerCase();
      const handoff = params.get('oauth_handoff') === '1';
      // OAuth codes are short-lived credentials. Remove them from the address
      // bar before making requests or rendering UI so they are not retained in history.
      window.history.replaceState({}, document.title, window.location.pathname);

      const names: Record<string, string> = {
        google: 'Google',
        apple: 'Apple',
        microsoft: 'Microsoft',
        github: 'GitHub',
      };
      setProviderName(names[provider] || 'Enterprise SSO');

      if (!code && !handoff) {
        setErrorMsg('Authorization code not provided. Please attempt sign in again.');
        return;
      }

      try {
        if (handoff) {
          const exchanged = await authApi.consumeOAuthHandoff(provider);
          if (!exchanged.success || !exchanged.data) {
            setErrorMsg(exchanged.message || 'OAuth handoff expired. Please try again.');
            return;
          }
          if (exchanged.data.intent === 'LINK') {
            sessionStorage.removeItem('hyrr_oauth_link_mode');
            const currentUser = authApi.getStoredUser();
            window.location.replace(ROLE_REDIRECT_MAP[currentUser?.role || 'USER'] || '/app/user/');
            return;
          }
          sessionStorage.removeItem('hyrr_oauth_link_mode');
          const res = { success: true, data: exchanged.data.authentication };
          if (!res.data) {
            setErrorMsg('Authentication response was incomplete. Please sign in again.');
            return;
          }
          if (res.data.requiresTwoFactor && res.data.tempToken) {
            sessionStorage.setItem('hyrr_2fa_temp_token', res.data.tempToken);
            if (res.data.twoFactorEmail) sessionStorage.setItem('hyrr_2fa_email', res.data.twoFactorEmail);
            if (res.data.twoFactorMethod) sessionStorage.setItem('hyrr_2fa_method', res.data.twoFactorMethod);
            window.location.replace('/2fa');
            return;
          }
          const user = res.data.user;
          const userIdKey = user?.id ? `hyrr_welcome_completed_${user.id}` : null;
          const emailKey = user?.email ? `hyrr_welcome_completed_email_${user.email}` : null;
          const welcomeDone = (userIdKey && localStorage.getItem(userIdKey) === 'true') ||
            (emailKey && localStorage.getItem(emailKey) === 'true');
          window.location.replace(welcomeDone ? (ROLE_REDIRECT_MAP[user?.role || 'USER'] || '/app/user/') : '/welcome');
          return;
        }

        const isLinkMode = sessionStorage.getItem('hyrr_oauth_link_mode') === 'true';
        sessionStorage.removeItem('hyrr_oauth_link_mode');
        if (isLinkMode && code) {
          const linkRes = await authApi.linkOAuthProvider(provider, code, state);
          if (!linkRes.success) {
            setErrorMsg(linkRes.message || 'Failed to link OAuth provider. Please try again.');
            return;
          }
          const currentUser = authApi.getStoredUser();
          window.location.replace(ROLE_REDIRECT_MAP[currentUser?.role || 'USER'] || '/app/user/');
          return;
        }

        const res = await authApi.handleOAuthCallback(provider, code!, state);
        if (!res.success) {
          setErrorMsg(res.message || 'OAuth authentication failed. Please sign in again.');
          return;
        }

        if (res.data?.requiresTwoFactor && res.data.tempToken) {
          sessionStorage.setItem('hyrr_2fa_temp_token', res.data.tempToken);
          if (res.data.twoFactorEmail) {
            sessionStorage.setItem('hyrr_2fa_email', res.data.twoFactorEmail);
          }
          if (res.data.twoFactorMethod) sessionStorage.setItem('hyrr_2fa_method', res.data.twoFactorMethod);
          window.location.replace('/2fa');
          return;
        }

        const user = res.data?.user;
        const userIdKey = user?.id ? `hyrr_welcome_completed_${user.id}` : null;
        const emailKey = user?.email ? `hyrr_welcome_completed_email_${user.email}` : null;
        const welcomeDone = (userIdKey && localStorage.getItem(userIdKey) === 'true') ||
          (emailKey && localStorage.getItem(emailKey) === 'true');

        if (!welcomeDone) {
          window.location.replace('/welcome');
          return;
        }

        window.location.replace(ROLE_REDIRECT_MAP[user?.role || 'USER'] || '/app/user/');
      } catch {
        setErrorMsg('Network error while completing authentication. Please retry.');
      }
    };

    executeCallback();
  }, []);

  return (
    <div className={authStyles.pageWrapper}>
      <AuthHeader />

      <main id="main-content" className={authStyles.mainContent}>
        <div className={`${authStyles.card} max-w-[440px] text-center p-8`}>
          {errorMsg ? (
            <div className="space-y-5 animate-in fade-in duration-200">
              <div className="mx-auto w-12 h-12 rounded-full bg-red-50 text-red-600 flex items-center justify-center ring-8 ring-red-50/50">
                <AlertCircle className="w-6 h-6" />
              </div>
              <h1 className="text-xl font-bold font-display tracking-tight text-slate-900">
                Authentication Failed
              </h1>
              <p className="text-xs text-red-600 leading-relaxed max-w-sm mx-auto">
                {errorMsg}
              </p>
              <button
                type="button"
                onClick={() => { window.location.href = '/login'; }}
                className="w-full flex items-center justify-center gap-2 py-2.5 px-4 rounded-xl text-sm font-semibold bg-slate-900 hover:bg-slate-800 text-white transition-all cursor-pointer"
              >
                <ArrowLeft className="w-4 h-4" />
                <span>Return to Sign In</span>
              </button>
            </div>
          ) : (
            <div className="space-y-5 py-4 animate-in fade-in duration-200">
              <div className="mx-auto w-12 h-12 rounded-full bg-blue-50 text-blue-600 flex items-center justify-center ring-8 ring-blue-50/50">
                <ShieldCheck className="w-6 h-6" />
              </div>
              <div>
                <h1 className="text-xl font-bold font-display tracking-tight text-slate-900">
                  Authenticating with {providerName}
                </h1>
                <p className="mt-2 text-xs text-slate-500 leading-relaxed max-w-xs mx-auto">
                  Verifying identity tokens and initializing your workspace session...
                </p>
              </div>
              <div className="flex items-center justify-center gap-2 text-blue-600 text-xs font-semibold pt-2">
                <Loader2 className="w-4 h-4 animate-spin" />
                <span>Connecting securely...</span>
              </div>
            </div>
          )}
        </div>
      </main>

      <AuthFooter />
    </div>
  );
};
