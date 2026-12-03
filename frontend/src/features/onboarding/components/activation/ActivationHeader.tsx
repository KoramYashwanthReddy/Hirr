import React from 'react';
import { X, ShieldCheck, Sparkles } from 'lucide-react';

interface ActivationHeaderProps {
  caseId: string;
  companyName: string;
  currentStep: number;
  onClose: () => void;
}

const STEPS = [
  { num: 1, label: '1. Plan Selection' },
  { num: 2, label: '2. Role Assignment' },
  { num: 3, label: '3. Security & Password' },
  { num: 4, label: '4. Workspace Launch' },
];

export const ActivationHeader: React.FC<ActivationHeaderProps> = ({
  caseId,
  companyName,
  currentStep,
  onClose,
}) => {
  return (
    <div className="relative bg-zinc-950 text-white p-5 sm:p-6 pb-5 shrink-0 border-b border-zinc-800">
      <button
        type="button"
        onClick={onClose}
        className="absolute top-5 right-5 text-zinc-400 hover:text-white p-1.5 rounded-full hover:bg-zinc-800 transition-colors cursor-pointer"
        aria-label="Close"
      >
        <X size={18} />
      </button>

      <div className="flex flex-wrap items-center justify-between gap-3 pr-10 mb-4">
        <div className="flex items-center gap-2">
          <span className="text-[10px] font-mono font-bold uppercase tracking-widest px-2.5 py-1 rounded-md bg-zinc-800 text-zinc-300 border border-zinc-700">
            {caseId}
          </span>
          <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
            <ShieldCheck size={12} className="text-emerald-400" /> 100% Statutory Clearance
          </span>
        </div>
        <div className="text-xs text-zinc-400 font-medium">
          Entity: <span className="text-white font-bold">{companyName}</span>
        </div>
      </div>

      <div className="space-y-1">
        <h2 className="text-xl sm:text-2xl font-extrabold font-display tracking-tight text-white flex items-center gap-2">
          <span>Enterprise Platform Activation</span>
          <Sparkles size={18} className="text-amber-400 shrink-0" />
        </h2>
        <p className="text-xs text-zinc-400 leading-relaxed max-w-2xl">
          Compliance verification is 100% complete. Select your enterprise subscription tier, assign your platform role, and set up your secure credentials to unlock your workspace.
        </p>
      </div>

      <div className="grid grid-cols-4 gap-2 pt-5 mt-4 border-t border-zinc-800/80">
        {STEPS.map((st) => (
          <div key={st.num} className="space-y-1.5">
            <div
              className={`h-1.5 rounded-full transition-all duration-300 ${
                currentStep > st.num
                  ? 'bg-emerald-500'
                  : currentStep === st.num
                  ? 'bg-blue-500 ring-2 ring-blue-500/30'
                  : 'bg-zinc-800'
              }`}
            />
            <span
              className={`text-[10px] font-bold block truncate ${
                currentStep > st.num
                  ? 'text-emerald-400'
                  : currentStep === st.num
                  ? 'text-white'
                  : 'text-zinc-500'
              }`}
            >
              {st.label}
            </span>
          </div>
        ))}
      </div>
    </div>
  );
};
