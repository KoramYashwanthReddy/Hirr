import { useState, useEffect, useCallback, FormEvent } from 'react';
import { authApi } from '../api/auth.api';
import { ROLE_REDIRECT_MAP } from '../data/auth.data';
import { TwoFactorChallengeState, SsoProviderId, UserSession } from '../types/auth.types';

export function useLoginForm() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(true);
  const [showPassword, setShowPassword] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [ssoLoading, setSsoLoading] = useState<SsoProviderId | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [twoFactorState, setTwoFactorState] = useState<TwoFactorChallengeState | null>(null);

  const getRoleRedirectUrl = useCallback((user?: UserSession): string => {
    const params = new URLSearchParams(window.location.search);
    const token = params.get('inviteToken') || params.get('token');
    if (token) return `/onboarding/role-activation?token=${encodeURIComponent(token)}`;
    const redirect = params.get('redirect');
    if (redirect && redirect.startsWith('/')) return redirect;
    const userIdKey = user?.id ? `hyrr_welcome_completed_${user.id}` : null;
    const emailKey = user?.email ? `hyrr_welcome_completed_email_${user.email}` : null;
    const welcomeDone = (userIdKey && localStorage.getItem(userIdKey) === 'true') ||
      (emailKey && localStorage.getItem(emailKey) === 'true');
    if (!welcomeDone) return '/welcome';
    if (user?.role === 'COMPANY_OWNER') {
      const coStatus = (localStorage.getItem('hyrr_company_status') || '').toUpperCase();
      if (!coStatus || (coStatus !== 'APPROVED' && coStatus !== 'VERIFIED')) {
        return '/onboarding/verification';
      }
    }
    return ROLE_REDIRECT_MAP[user?.role || 'USER'] || '/app/user/';
  }, []);

  const handlePostLoginRedirect = useCallback(async (user?: UserSession) => {
    if (user?.role === 'COMPANY_OWNER') {
      const isApproved = await authApi.checkCompanyOwnerApproval();
      if (!isApproved) {
        window.location.replace('/onboarding/verification');
        return;
      }
    }
    const isTrusted = localStorage.getItem('hyrr_trusted_device_choice') === 'TRUST';
    const params = new URLSearchParams(window.location.search);
    const token = params.get('inviteToken') || params.get('token');
    if (!isTrusted) {
      window.location.replace(token ? `/auth/device-trust/?inviteToken=${encodeURIComponent(token)}` : '/auth/device-trust/');
      return;
    }
    window.location.replace(getRoleRedirectUrl(user));
  }, [getRoleRedirectUrl]);

  useEffect(() => {
    const params = new URLSearchParams(window.location.search);
    const urlEmail = params.get('email');
    const savedEmail = localStorage.getItem('hyrr_remembered_email');
    if (urlEmail) setEmail(urlEmail);
    else if (savedEmail) setEmail(savedEmail);

    const token = authApi.getStoredToken();
    if (token) {
      authApi.getCurrentUser().then((res) => {
        if (res.success && res.data) handlePostLoginRedirect(res.data);
        else authApi.clearSession();
      });
    }
  }, [handlePostLoginRedirect]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (isLoading) return;
    setErrorMessage(null);

    const cleanEmail = email.trim();
    if (!cleanEmail || !password) {
      setErrorMessage('Please enter both your work email and password.');
      return;
    }

    if (rememberMe) localStorage.setItem('hyrr_remembered_email', cleanEmail);
    else localStorage.removeItem('hyrr_remembered_email');

    setIsLoading(true);
    try {
      const res = await authApi.login({ email: cleanEmail, password, rememberMe });
      if (!res.success) {
        let msg = res.message || 'Login failed. Please check your credentials.';
        if (msg.toLowerCase().includes('bad credentials')) {
          msg = 'Incorrect email or password. Please verify your registered email and try again.';
        }
        setErrorMessage(msg);
        return;
      }
      if (res.data?.requiresTwoFactor) {
        setTwoFactorState({
          requiresTwoFactor: true,
          tempToken: res.data.tempToken || '',
          twoFactorEmail: res.data.twoFactorEmail || cleanEmail,
        });
        return;
      }
      handlePostLoginRedirect(res.data?.user);
    } catch (err) {
      setErrorMessage(err instanceof Error ? err.message : 'Network error during login.');
    } finally {
      setIsLoading(false);
    }
  };

  const handleOAuth = async (provider: SsoProviderId) => {
    if (isLoading || ssoLoading) return;
    setErrorMessage(null);
    if (provider === 'apple') {
      setErrorMessage('Apple Single Sign-On is not currently enabled for this workspace.');
      return;
    }
    setSsoLoading(provider);
    try {
      const res = await authApi.startOAuth(provider);
      if (res.authUrl) window.location.href = res.authUrl;
      else setErrorMessage(`Single Sign-On URL not received for ${provider}.`);
    } catch {
      setErrorMessage(`Failed to initiate ${provider} single sign-on.`);
    } finally {
      setSsoLoading(null);
    }
  };

  return {
    email,
    setEmail,
    password,
    setPassword,
    rememberMe,
    setRememberMe,
    showPassword,
    setShowPassword,
    isLoading,
    ssoLoading,
    errorMessage,
    setErrorMessage,
    twoFactorState,
    setTwoFactorState,
    handleSubmit,
    handleOAuth,
    handlePostLoginRedirect,
  };
}
