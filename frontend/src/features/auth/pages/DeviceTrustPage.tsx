import React, { useState, useEffect } from 'react';
import { Laptop, ShieldCheck, Check, ArrowRight, Loader2, AlertCircle } from 'lucide-react';
import { authApi } from '../api/auth.api';
import { ROLE_REDIRECT_MAP } from '../data/auth.data';
import { AuthHeader } from '../components/AuthHeader';
import { AuthFooter } from '../components/AuthFooter';
import { authStyles } from '../styles/auth.styles';

export const DeviceTrustPage: React.FC = () => {
  const [trustChoice, setTrustChoice] = useState<'TRUST' | 'DONT_TRUST'>('DONT_TRUST');
  const [deviceInfo, setDeviceInfo] = useState<string>('Your Browser & Workstation');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    const fetchInfo = async () => {
      try {
        const res = await authApi.getDeviceInfo();
        if (res.success && res.data) {
          const name = res.data.userAgent || `${res.data.ipAddress || 'Current IP'} • Verified Session`;
          setDeviceInfo(name);
          if (res.data.isCurrentlyTrusted) {
            setTrustChoice('TRUST');
          }
        }
      } catch {
        // Fallback to default
      }
    };
    fetchInfo();
  }, []);

  const handleContinue = async () => {
    if (isSubmitting) return;
    setIsSubmitting(true);
    setErrorMessage(null);
    const shouldTrust = trustChoice === 'TRUST';

    try {
      const result = await authApi.updateDeviceTrust(shouldTrust);
      if (!result.success) throw new Error(result.message || 'Could not save this device preference. Please try again.');
      if (shouldTrust) localStorage.setItem('hyrr_trusted_device_choice', 'TRUST');
      else localStorage.removeItem('hyrr_trusted_device_choice');

      const user = authApi.getStoredUser();
      const userIdKey = user?.id ? `hyrr_welcome_completed_${user.id}` : null;
      const emailKey = user?.email ? `hyrr_welcome_completed_email_${user.email}` : null;
      const welcomeDone = (userIdKey && localStorage.getItem(userIdKey) === 'true') ||
        (emailKey && localStorage.getItem(emailKey) === 'true');

      if (!welcomeDone) return window.location.replace('/welcome');
      if (user?.role === 'COMPANY_OWNER') {
        const coStatus = (localStorage.getItem('hyrr_company_status') || '').toUpperCase();
        if (!coStatus || (coStatus !== 'APPROVED' && coStatus !== 'VERIFIED')) {
          return window.location.replace('/onboarding/verification');
        }
      }
      window.location.replace(ROLE_REDIRECT_MAP[user?.role || 'USER'] || '/app/user/');
    } catch (error) {
      setErrorMessage(error instanceof Error ? error.message : 'Could not save this device preference. Please try again.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className={authStyles.pageWrapper}>
      <AuthHeader />

      <main id="main-content" className={authStyles.mainContent}>
        <div className={`${authStyles.card} max-w-[460px] p-6 sm:p-8 space-y-6 shadow-sm`}>
          <div className="text-center">
            <div className="mx-auto w-12 h-12 rounded-full bg-blue-50 text-blue-600 flex items-center justify-center mb-3.5 ring-8 ring-blue-50/50">
              <ShieldCheck className="w-6 h-6" />
            </div>
            <h1 className="text-xl sm:text-2xl font-bold font-display tracking-tight text-slate-900">
              Trust this device?
            </h1>
            <p className="mt-1.5 text-xs sm:text-sm text-slate-500 leading-relaxed max-w-sm mx-auto">
              Authorize this workstation so Hirr can remember your browser session securely.
            </p>
          </div>

          <div className="p-3 rounded-xl bg-slate-50 border border-slate-200/80 flex items-center gap-3 text-left">
            <div className="w-9 h-9 rounded-lg bg-white border border-slate-200 flex items-center justify-center text-slate-600 shrink-0">
              <Laptop size={18} />
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-xs font-semibold text-slate-800 truncate">{deviceInfo}</p>
              <p className="text-[11px] text-slate-500">Active secure browser session</p>
            </div>
          </div>

          {errorMessage && (
            <div role="alert" className="p-3 rounded-xl border border-red-200 bg-red-50 text-xs text-red-700 flex items-start gap-2">
              <AlertCircle size={16} className="shrink-0 mt-0.5" />
              <span>{errorMessage}</span>
            </div>
          )}

          <div className="space-y-3">
            <button
              type="button"
              onClick={() => setTrustChoice('TRUST')}
              className={`w-full p-4 rounded-xl border-2 text-left transition-all cursor-pointer flex items-start gap-3.5 ${
                trustChoice === 'TRUST'
                  ? 'border-blue-600 bg-blue-50/30 ring-4 ring-blue-600/10'
                  : 'border-slate-200 bg-white hover:border-slate-300'
              }`}
            >
              <div className={`w-5 h-5 rounded-full border-2 mt-0.5 flex items-center justify-center shrink-0 ${
                trustChoice === 'TRUST' ? 'border-blue-600 bg-blue-600 text-white' : 'border-slate-300 bg-white'
              }`}>
                {trustChoice === 'TRUST' && <Check size={12} strokeWidth={3} />}
              </div>
              <div className="flex-1">
                <p className="text-sm font-semibold text-slate-900">Trust this device for 30 days</p>
                <p className="text-xs text-slate-500 mt-0.5">
                  You will not be prompted for two-factor verification codes on this browser for 30 days.
                </p>
              </div>
            </button>

            <button
              type="button"
              onClick={() => setTrustChoice('DONT_TRUST')}
              className={`w-full p-4 rounded-xl border-2 text-left transition-all cursor-pointer flex items-start gap-3.5 ${
                trustChoice === 'DONT_TRUST'
                  ? 'border-blue-600 bg-blue-50/30 ring-4 ring-blue-600/10'
                  : 'border-slate-200 bg-white hover:border-slate-300'
              }`}
            >
              <div className={`w-5 h-5 rounded-full border-2 mt-0.5 flex items-center justify-center shrink-0 ${
                trustChoice === 'DONT_TRUST' ? 'border-blue-600 bg-blue-600 text-white' : 'border-slate-300 bg-white'
              }`}>
                {trustChoice === 'DONT_TRUST' && <Check size={12} strokeWidth={3} />}
              </div>
              <div className="flex-1">
                <p className="text-sm font-semibold text-slate-900">Do not trust (Ask every time)</p>
                <p className="text-xs text-slate-500 mt-0.5">
                  Require two-step verification code on every subsequent sign-in.
                </p>
              </div>
            </button>
          </div>

          <button
            type="button"
            onClick={handleContinue}
            disabled={isSubmitting}
            className="w-full flex items-center justify-center gap-2 py-3 px-4 rounded-xl text-sm font-semibold bg-slate-900 hover:bg-slate-800 text-white shadow-xs hover:shadow-sm active:scale-[0.99] transition-all cursor-pointer disabled:opacity-50 min-h-[46px]"
          >
            {isSubmitting ? (
              <span className="flex items-center gap-2">
                <Loader2 size={16} className="animate-spin" /> Saving Preferences...
              </span>
            ) : (
              <span className="flex items-center gap-2">
                Save &amp; Continue <ArrowRight size={16} />
              </span>
            )}
          </button>
        </div>
      </main>

      <AuthFooter />
    </div>
  );
};
