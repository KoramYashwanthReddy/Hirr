import React from 'react';
import { Check, X } from 'lucide-react';
import { PasswordStrengthResult } from '../types/auth.types';

interface PasswordStrengthMeterProps {
  strength: PasswordStrengthResult;
  visible: boolean;
}

export const PasswordStrengthMeter: React.FC<PasswordStrengthMeterProps> = ({
  strength,
  visible,
}) => {
  const isAllMatched =
    strength.checks.length &&
    strength.checks.upper &&
    strength.checks.lower &&
    strength.checks.number &&
    strength.checks.special;

  if (!visible || isAllMatched) return null;

  const { label, color, segments, checks } = strength;

  return (
    <div className="mt-2 space-y-2 rounded-xl border border-slate-200/90 bg-slate-50/80 p-2.5 sm:p-3 text-xs animate-in fade-in duration-200">
      {/* 4-segment progress bar */}
      <div className="space-y-1">
        <div className="flex items-center justify-between text-[11px] font-medium text-slate-600">
          <span>Password strength</span>
          <span className="font-semibold text-slate-800">{label}</span>
        </div>
        <div className="grid grid-cols-4 gap-1 sm:gap-1.5" aria-hidden="true">
          {[1, 2, 3, 4].map((seg) => (
            <div
              key={seg}
              className={`h-1.5 rounded-full transition-colors duration-200 ${
                seg <= segments ? color : 'bg-slate-200'
              }`}
            />
          ))}
        </div>
      </div>

      {/* Requirement rules list */}
      <div className="grid grid-cols-1 xs:grid-cols-2 gap-x-2 gap-y-1 sm:gap-y-1.5 pt-1 text-[11px] text-slate-600">
        <div className="flex items-center gap-1.5">
          {checks.length ? (
            <Check className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
          ) : (
            <X className="w-3.5 h-3.5 text-slate-400 shrink-0" />
          )}
          <span className={checks.length ? 'text-slate-800 font-medium' : 'text-slate-500'}>
            12+ characters
          </span>
        </div>

        <div className="flex items-center gap-1.5">
          {checks.upper ? (
            <Check className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
          ) : (
            <X className="w-3.5 h-3.5 text-slate-400 shrink-0" />
          )}
          <span className={checks.upper ? 'text-slate-800 font-medium' : 'text-slate-500'}>
            Uppercase (A-Z)
          </span>
        </div>

        <div className="flex items-center gap-1.5">
          {checks.lower ? (
            <Check className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
          ) : (
            <X className="w-3.5 h-3.5 text-slate-400 shrink-0" />
          )}
          <span className={checks.lower ? 'text-slate-800 font-medium' : 'text-slate-500'}>
            Lowercase (a-z)
          </span>
        </div>

        <div className="flex items-center gap-1.5">
          {checks.number ? (
            <Check className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
          ) : (
            <X className="w-3.5 h-3.5 text-slate-400 shrink-0" />
          )}
          <span className={checks.number ? 'text-slate-800 font-medium' : 'text-slate-500'}>
            Number (0-9)
          </span>
        </div>

        <div className="flex items-center gap-1.5 col-span-1 xs:col-span-2">
          {checks.special ? (
            <Check className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
          ) : (
            <X className="w-3.5 h-3.5 text-slate-400 shrink-0" />
          )}
          <span className={checks.special ? 'text-slate-800 font-medium' : 'text-slate-500'}>
            Special character (!@#$%^&*)
          </span>
        </div>
      </div>
    </div>
  );
};
