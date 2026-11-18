import React from 'react';
import { Link } from 'react-router-dom';
import { Check, Info, ArrowRight, ArrowLeft } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';

interface ForgotPasswordSuccessProps {
  email: string;
  onTryAgain: () => void;
}

export const ForgotPasswordSuccess: React.FC<ForgotPasswordSuccessProps> = ({
  email,
  onTryAgain,
}) => {
  return (
    <div className="space-y-6 text-center animate-in fade-in duration-200">
      <div className="w-12 h-12 rounded-full bg-emerald-50 text-emerald-600 flex items-center justify-center mx-auto">
        <Check className="w-6 h-6 stroke-[2.5]" aria-hidden="true" />
      </div>

      <div>
        <h2 className="text-xl sm:text-2xl font-bold font-display tracking-tight text-slate-900">
          Check your inbox
        </h2>
        <p className="mt-2 text-xs sm:text-sm text-slate-500 max-w-xs mx-auto leading-relaxed">
          We sent a secure password reset link to
          <strong className="block mt-1 font-semibold text-slate-900 break-all">{email}</strong>
        </p>
      </div>

      <div className="p-3.5 rounded-xl border border-slate-200/80 bg-slate-50 text-xs text-slate-600 flex items-start gap-2.5 text-left">
        <Info className="w-4 h-4 text-slate-400 shrink-0 mt-0.5" />
        <span className="leading-relaxed">
          Didn&apos;t receive the email? Check your spam folder or try requesting another link.
        </span>
      </div>

      <button
        type="button"
        onClick={onTryAgain}
        className={authStyles.submitButton}
      >
        <span>Try a different email</span>
        <ArrowRight className="w-4 h-4" />
      </button>

      <div className="pt-2">
        <Link
          to="/login"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-slate-800 transition-colors"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          <span>Back to Sign In</span>
        </Link>
      </div>
    </div>
  );
};
