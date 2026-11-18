import React from 'react';
import { CheckCircle2, ArrowRight } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';

interface ResetPasswordSuccessModalProps {
  countdown: number;
  onProceed: () => void;
}

export const ResetPasswordSuccessModal: React.FC<ResetPasswordSuccessModalProps> = ({
  countdown,
  onProceed,
}) => {
  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="reset-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-xs animate-in fade-in duration-200"
    >
      <div className="w-full max-w-sm rounded-2xl bg-white p-7 text-center shadow-2xl border border-slate-100 space-y-5 animate-in zoom-in-95 duration-200">
        <div className="w-14 h-14 rounded-full bg-emerald-50 text-emerald-600 flex items-center justify-center mx-auto">
          <CheckCircle2 className="w-8 h-8" />
        </div>

        <div>
          <h2 id="reset-modal-title" className="text-xl font-bold font-display text-slate-900">
            Password Changed!
          </h2>
          <p className="mt-2 text-xs sm:text-sm text-slate-500 leading-relaxed">
            Your password has been changed successfully. You can now use your new password to sign in.
          </p>
        </div>

        <div className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-slate-100 text-slate-600 text-xs font-medium">
          <span className="font-bold text-slate-900">{countdown}s</span>
          <span>auto-redirecting to sign in</span>
        </div>

        <button
          type="button"
          onClick={onProceed}
          className={authStyles.submitButton}
        >
          <span>Proceed to Sign In</span>
          <ArrowRight className="w-4 h-4" />
        </button>
      </div>
    </div>
  );
};
