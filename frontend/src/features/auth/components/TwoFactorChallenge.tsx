import { loginPasskey } from '../api/passkeys';
import React, { useState, useEffect, FormEvent } from 'react';
import { ShieldCheck, ArrowLeft, Loader2, AlertCircle, CheckCircle2, Mail } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';
import { authApi } from '../api/auth.api';
import { resolvePostLoginRedirectUrl } from '../utils/post-login-redirect';
import { SixDigitOtpInput } from './SixDigitOtpInput';
import { TwoFactorChallengeState, UserSession } from '../types/auth.types';

interface TwoFactorChallengeProps {
  challenge?: TwoFactorChallengeState;
  onSuccess?: (user?: UserSession) => void;
  onCancel?: () => void;
}

export const TwoFactorChallenge: React.FC<TwoFactorChallengeProps> = ({
  challenge,
  onSuccess,
  onCancel,
}) => {
  const [code, setCode] = useState('');
  const [usingRecoveryCode, setUsingRecoveryCode] = useState(false);
  const [rememberDevice, setRememberDevice] = useState(false);
  const [isVerifying, setIsVerifying] = useState(false);
  const [isResending, setIsResending] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [resendNotice, setResendNotice] = useState<string | null>(null);
  const [resendCountdown, setResendCountdown] = useState(60);

  const tempToken = challenge?.tempToken || (typeof window !== 'undefined' ? sessionStorage.getItem('hyrr_2fa_temp_token') || '' : '');
  const displayEmail = challenge?.twoFactorEmail || (typeof window !== 'undefined' ? sessionStorage.getItem('hyrr_2fa_email') || 'your email' : 'your email');
  const method = challenge?.twoFactorMethod || (typeof window !== 'undefined' ? sessionStorage.getItem('hyrr_2fa_method') : null) || 'EMAIL_OTP';
  const passkey = method === 'WEBAUTHN' && !usingRecoveryCode;
  const emailOtp = method === 'EMAIL_OTP';

  const clearPendingChallenge = () => {
    sessionStorage.removeItem('hyrr_2fa_temp_token');
    sessionStorage.removeItem('hyrr_2fa_email');
    sessionStorage.removeItem('hyrr_2fa_method');
  };

  useEffect(() => {
    if (resendCountdown <= 0) return;
    const timer = setInterval(() => setResendCountdown((c) => c - 1), 1000);
    return () => clearInterval(timer);
  }, [resendCountdown]);

  const handlePostVerification = async (user?: UserSession) => {
    if (rememberDevice) localStorage.setItem('hyrr_trusted_device_choice', 'TRUST');
    else localStorage.removeItem('hyrr_trusted_device_choice');
    clearPendingChallenge();
    if (onSuccess) return onSuccess(user);
    const targetUrl = await resolvePostLoginRedirectUrl(user);
    window.location.replace(targetUrl);
  };

  const executeVerify = async (codeToVerify: string) => {
    if (isVerifying) return;
    setErrorMsg(null);
    const cleanCode = codeToVerify.trim();
    if (!passkey && (usingRecoveryCode ? cleanCode.length < 20 : !/^\d{6}$/.test(cleanCode))) {
      return setErrorMsg(usingRecoveryCode ? 'Enter a valid unused recovery code.' : 'Please enter all 6 digits of the verification code.');
    }
    if (!tempToken) return setErrorMsg('No active verification session found. Please sign in again.');

    setIsVerifying(true);
    try {
      if (passkey) {
        const data = await loginPasskey(tempToken);
        if (!data) throw new Error('Sign in again.');
        authApi.saveSession(data);
        await handlePostVerification(data.user);
        return;
      }
      const res = usingRecoveryCode
        ? await authApi.verifyRecoveryCode(tempToken, cleanCode)
        : await authApi.verifyTwoFactor({ tempToken, code: cleanCode, rememberDevice });
      if (!res.success) return setErrorMsg(res.message || 'Invalid or expired verification code.');
      handlePostVerification(res.data?.user);
    } catch (error) {
      setErrorMsg(error instanceof Error ? error.message : 'Could not verify. Try again.');
    } finally {
      setIsVerifying(false);
    }
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    executeVerify(code);
  };

  const handleResend = async () => {
    if (resendCountdown > 0 || isVerifying || isResending) return;
    if (!tempToken) return setErrorMsg('Session expired. Please sign in again.');
    setIsResending(true);
    setErrorMsg(null);
    setResendNotice(null);
    try {
      const res = await authApi.resendTwoFactor(tempToken);
      if (!res.success) return setErrorMsg(res.message || 'Failed to resend verification code.');
      setResendCountdown(60);
      setCode('');
      setResendNotice('A new 6-digit verification code has been dispatched to your email.');
    } catch {
      setErrorMsg('Network error while requesting a new code.');
    } finally {
      setIsResending(false);
    }
  };

  return (
    <div className="space-y-6 animate-in fade-in duration-200">
      <div className="text-center">
        <div className="mx-auto w-12 h-12 rounded-full bg-blue-50 text-blue-600 flex items-center justify-center mb-3.5 ring-8 ring-blue-50/50">
          <ShieldCheck className="w-6 h-6" />
        </div>
        <h1 className="text-xl sm:text-2xl font-bold font-display tracking-tight text-slate-900">
          Two-Step Verification
        </h1>
        <p className="mt-2 text-xs sm:text-sm text-slate-500 leading-relaxed text-center">
          {passkey ? 'Use your passkey or insert your security key.' : usingRecoveryCode ? 'Enter one unused recovery code.' : emailOtp ? 'Enter the 6-digit code sent to' : 'Enter the current 6-digit code from your authenticator app.'}
        </p>
        {emailOtp && !usingRecoveryCode && <div className="mt-2 flex items-center justify-center">
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-slate-100/90 border border-slate-200/80 text-xs font-semibold text-slate-900 shadow-2xs">
            <Mail className="w-3.5 h-3.5 text-blue-600 shrink-0" />
            <span className="font-mono tracking-tight">{displayEmail}</span>
          </span>
        </div>}
      </div>

      {resendNotice && (
        <div role="status" className="p-3 rounded-xl border border-emerald-200 bg-emerald-50 text-xs text-emerald-800 flex items-start gap-2">
          <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
          <span className="flex-1 font-medium">{resendNotice}</span>
        </div>
      )}

      {errorMsg && (
        <div role="alert" className={`${authStyles.alertBanner} ${authStyles.alertBannerError} flex items-start gap-2.5`}>
          <AlertCircle className="w-4 h-4 text-red-600 shrink-0 mt-0.5" />
          <span className="flex-1">{errorMsg}</span>
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-5 pt-1" noValidate>
        {!passkey && <div>
          <label htmlFor="auth-factor-code" className="block text-center text-xs font-semibold text-slate-700 mb-2 tracking-wide">
            {usingRecoveryCode ? 'Recovery code' : '6-digit verification code'}
          </label>
          {usingRecoveryCode ? <input id="auth-factor-code" autoComplete="one-time-code" value={code}
            onChange={(event) => setCode(event.target.value.slice(0, 64))} disabled={isVerifying}
            className="w-full rounded-xl border border-slate-300 px-3 py-3 text-center font-mono text-sm tracking-wide" /> : <div className="flex justify-center w-full">
            <SixDigitOtpInput
              value={code}
              onChange={(val) => {
                setCode(val);
                if (errorMsg) setErrorMsg(null);
              }}
              onComplete={(fullCode) => executeVerify(fullCode)}
              disabled={isVerifying}
              hasError={Boolean(errorMsg)}
            />
          </div>}
        </div>}

        {!passkey && !usingRecoveryCode && <div className="flex items-center justify-center gap-2 pt-1 text-center">
          <input
            id="remember-device"
            type="checkbox"
            checked={rememberDevice}
            onChange={(e) => setRememberDevice(e.target.checked)}
            className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500/20 cursor-pointer shrink-0"
            disabled={isVerifying}
          />
          <label htmlFor="remember-device" className="text-xs text-slate-600 select-none cursor-pointer hover:text-slate-900 transition-colors">
            Trust this device for 30 days
          </label>
        </div>}

        <button
          type="submit"
          disabled={isVerifying || (!passkey && code.trim().length < (usingRecoveryCode ? 20 : 6))}
          className="w-full flex items-center justify-center gap-2 py-3 px-4 rounded-xl text-sm font-semibold bg-slate-900 hover:bg-slate-800 text-white shadow-xs hover:shadow-sm active:scale-[0.99] transition-all duration-150 disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer min-h-[46px]"
        >
          {isVerifying ? (
            <span className="flex items-center justify-center gap-2">
              <Loader2 className="w-4 h-4 animate-spin" /> Verifying...
            </span>
          ) : (
            <span>{passkey ? 'Use passkey or security key' : 'Verify & Continue'}</span>
          )}
        </button>

        {emailOtp && !usingRecoveryCode && <div className="flex items-center justify-between text-xs text-slate-500 pt-1 px-1">
          <span>Didn&apos;t receive the code?</span>
          <button
            type="button"
            onClick={handleResend}
            disabled={resendCountdown > 0 || isVerifying || isResending}
            className="font-semibold text-blue-600 hover:text-blue-700 hover:underline disabled:text-slate-400 disabled:no-underline transition-colors cursor-pointer disabled:cursor-not-allowed"
          >
            {resendCountdown > 0 ? `Resend code (${resendCountdown}s)` : 'Resend code'}
          </button>
        </div>}

        <button type="button" disabled={isVerifying} onClick={() => { setUsingRecoveryCode((value) => !value); setCode(''); setErrorMsg(null); }}
          className="w-full py-1 text-xs font-semibold text-blue-600 hover:underline disabled:opacity-50">
          {usingRecoveryCode ? method === 'WEBAUTHN' ? 'Use a passkey' : 'Use an authenticator code' : 'Use a recovery code'}
        </button>

        <div className="pt-2 border-t border-slate-100">
          <button
            type="button"
            onClick={() => {
              clearPendingChallenge();
              if (onCancel) onCancel();
              else window.location.href = '/login';
            }}
            disabled={isVerifying}
            className="w-full py-1.5 flex items-center justify-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-slate-800 transition-colors cursor-pointer"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            <span>Back to sign in</span>
          </button>
        </div>
      </form>
    </div>
  );
};
