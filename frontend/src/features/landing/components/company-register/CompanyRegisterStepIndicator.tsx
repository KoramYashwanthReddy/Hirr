import React from 'react';
import { Check } from 'lucide-react';

interface CompanyRegisterStepIndicatorProps {
  currentStep: number;
}

const STEPS = [
  { num: 1, label: 'Email' },
  { num: 2, label: 'Profile' },
  { num: 3, label: 'Details' },
  { num: 4, label: 'Verification' },
  { num: 5, label: 'Team' },
  { num: 6, label: 'Review' },
];

export const CompanyRegisterStepIndicator: React.FC<CompanyRegisterStepIndicatorProps> = ({
  currentStep,
}) => {
  return (
    <nav aria-label="Onboarding Progress" className="w-full max-w-xl mx-auto mb-8 sm:mb-10 px-4">
      <div className="relative flex items-center justify-between">
        {/* Background connector track line */}
        <div
          className="absolute top-4 left-6 right-6 h-0.5 bg-slate-200 z-0"
          aria-hidden="true"
        />

        {/* Dynamic completed track fill */}
        <div
          className={`absolute top-4 left-6 h-0.5 bg-slate-900 transition-all duration-300 z-0 ${
            currentStep <= 1
              ? 'w-0'
              : currentStep === 2
              ? 'w-[20%]'
              : currentStep === 3
              ? 'w-[40%]'
              : currentStep === 4
              ? 'w-[60%]'
              : currentStep === 5
              ? 'w-[80%]'
              : 'w-[calc(100%-3rem)]'
          }`}
          aria-hidden="true"
        />

        {STEPS.map((s) => {
          const isDone = currentStep > s.num;
          const isCurrent = currentStep === s.num;

          return (
            <div
              key={s.num}
              className="relative z-10 flex flex-col items-center"
            >
              <div
                className={`flex h-8 w-8 items-center justify-center rounded-full text-xs font-semibold transition-all duration-200 ${
                  isCurrent
                    ? 'bg-slate-900 text-white ring-4 ring-slate-900/10 font-bold shadow-xs scale-105'
                    : isDone
                    ? 'bg-slate-900 text-white font-bold'
                    : 'bg-white text-slate-400 border border-slate-200'
                }`}
                aria-current={isCurrent ? 'step' : undefined}
              >
                {isDone ? <Check size={14} className="stroke-[3]" /> : s.num}
              </div>

              <span
                className={`mt-2 text-xs transition-colors ${
                  isCurrent
                    ? 'text-slate-900 font-bold'
                    : isDone
                    ? 'text-slate-700 font-medium'
                    : 'text-slate-400 font-normal'
                }`}
              >
                {s.label}
              </span>
            </div>
          );
        })}
      </div>
    </nav>
  );
};
