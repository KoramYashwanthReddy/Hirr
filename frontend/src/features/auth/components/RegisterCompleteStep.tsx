import React from 'react';
import { CheckCircle2, ArrowRight, Sparkles } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';

interface RegisterCompleteStepProps {
  email: string;
  onContinue: () => void;
}

export const RegisterCompleteStep: React.FC<RegisterCompleteStepProps> = ({
  email,
  onContinue,
}) => {
  const savedName = typeof window !== 'undefined' ? localStorage.getItem('hyrr_user_name') : null;
  const savedHeadline = typeof window !== 'undefined' ? localStorage.getItem('hyrr_user_headline') : null;

  return (
    <div className="space-y-6 text-center animate-in fade-in duration-300 py-3">
      <div className="mx-auto w-14 h-14 rounded-2xl bg-emerald-50 border border-emerald-100 text-emerald-600 flex items-center justify-center shadow-xs">
        <CheckCircle2 className="w-8 h-8" />
      </div>

      <div>
        <h2 className="text-2xl font-bold font-display tracking-tight text-slate-900">
          {savedName ? `Welcome, ${savedName}!` : 'Account created!'}
        </h2>
        {savedHeadline && (
          <p className="text-xs font-semibold text-blue-600 mt-1">{savedHeadline}</p>
        )}
        <div className="mt-2 inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200 text-xs font-semibold">
          <Sparkles size={12} className="text-emerald-600 shrink-0" />
          <span>Profile ~40% Initialized</span>
        </div>
        <p className="mt-2 text-sm text-slate-500 leading-relaxed max-w-xs mx-auto">
          Your profile credentials for <span className="font-semibold text-slate-800">{email}</span> have been established.
        </p>
      </div>

      <button
        type="button"
        onClick={onContinue}
        id="btn-go-to-workspace"
        className={authStyles.submitButton}
      >
        <span>Continue to Workspace</span>
        <ArrowRight className="w-4 h-4 transition-transform group-hover:translate-x-0.5" />
      </button>
    </div>
  );
};
