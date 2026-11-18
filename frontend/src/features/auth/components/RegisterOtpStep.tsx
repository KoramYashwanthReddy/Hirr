import React, { FormEvent } from 'react';
import { ArrowLeft, Loader2, CheckCircle2, AlertCircle, Mail } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';
import { SixDigitOtpInput } from './SixDigitOtpInput';

interface RegisterOtpStepProps {
  email: string;
  otp: string;
  setOtp: (val: string) => void;
  isLoading: boolean;
  errorMessage: string | null;
  resendNotice: string | null;
  resendCountdown: number;
  onVerify: (e?: FormEvent, codeOverride?: string) => void;
  onResend: () => void;
  onBack: () => void;
}

export const RegisterOtpStep: React.FC<RegisterOtpStepProps> = ({
  email,
  otp,
  setOtp,
  isLoading,
  errorMessage,
  resendNotice,
  resendCountdown,
  onVerify,
  onResend,
  onBack,
}) => {
  const isComplete = otp.trim().length === 6;

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!isLoading && isComplete) {
      onVerify(e, otp.trim());
    }
  };

  const handleAutoComplete = (code: string) => {
    if (!isLoading && code.trim().length === 6) {
      onVerify(undefined, code.trim());
    }
  };

  return (
    <div className="space-y-6 animate-in fade-in duration-200">
      <button
        type="button"
        onClick={onBack}
        className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-slate-800 transition-colors cursor-pointer"
        aria-label="Back to account registration details"
      >
        <ArrowLeft className="w-3.5 h-3.5" />
        <span>Back to details</span>
      </button>

      {/* Header with Mail Icon */}
      <div className="text-center">
        <div className="w-12 h-12 rounded-full bg-blue-50 text-blue-600 flex items-center justify-center mx-auto mb-3">
          <Mail className="w-6 h-6" aria-hidden="true" />
        </div>
        <h2 className="text-xl font-bold font-display tracking-tight text-slate-900">
          Check your inbox
        </h2>
        <p className="mt-1.5 text-xs text-slate-500 leading-relaxed max-w-xs mx-auto">
          We sent a 6-digit verification code to{' '}
          <span className="font-semibold text-slate-800 break-all">{email}</span>
        </p>
      </div>

      {/* Resend confirmation notification (if user requested resend) */}
      {resendNotice && (
        <div
          role="status"
          className="p-3 rounded-xl border border-emerald-200 bg-emerald-50 text-xs text-emerald-800 flex items-start gap-2 animate-in fade-in duration-200"
        >
          <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
          <span className="flex-1 font-medium">{resendNotice}</span>
        </div>
      )}

      {/* Error alert banner */}
      {errorMessage && (
        <div
          role="alert"
          aria-live="assertive"
          className={`${authStyles.alertBanner} ${authStyles.alertBannerError} flex items-start gap-2.5`}
        >
          <AlertCircle className="w-4 h-4 text-red-600 shrink-0 mt-0.5" />
          <span className="flex-1">{errorMessage}</span>
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-5" noValidate>
        <div>
          <label className="block text-center text-xs font-semibold text-slate-700 mb-2">
            Enter 6-digit verification code
          </label>
          <SixDigitOtpInput
            value={otp}
            onChange={setOtp}
            onComplete={handleAutoComplete}
            disabled={isLoading}
            hasError={Boolean(errorMessage)}
          />
        </div>

        {/* Resend row */}
        <div className="flex items-center justify-between text-xs text-slate-500 pt-1">
          <span>Didn&apos;t receive the code?</span>
          <button
            type="button"
            onClick={onResend}
            disabled={resendCountdown > 0 || isLoading}
            className="font-semibold text-blue-600 hover:text-blue-700 hover:underline disabled:text-slate-400 disabled:no-underline transition-colors cursor-pointer disabled:cursor-not-allowed"
          >
            {resendCountdown > 0 ? `Resend code (${resendCountdown}s)` : 'Resend code'}
          </button>
        </div>

        {/* CTA Button */}
        <button
          type="submit"
          disabled={isLoading || !isComplete}
          className={`${authStyles.submitButton} disabled:opacity-50 disabled:cursor-not-allowed`}
        >
          {isLoading ? (
            <>
              <Loader2 className="w-4 h-4 animate-spin" />
              <span>Verifying code...</span>
            </>
          ) : (
            <span>Verify & Complete Registration</span>
          )}
        </button>
      </form>
    </div>
  );
};
