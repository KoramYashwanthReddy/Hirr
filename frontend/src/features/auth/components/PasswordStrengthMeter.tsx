import React from 'react';
import { Check, X } from 'lucide-react';
import { PasswordStrengthResult } from '../types/auth.types';

interface PasswordStrengthMeterProps {
  strength: PasswordStrengthResult;
  visible: boolean;
}

export const PasswordStrengthMeter: React.FC<PasswordStrengthMeterProps> = ({ strength, visible }) => {
  if (!visible) return null;
  const { label, color, segments, checks } = strength;
  return (
    <div className="mt-2 space-y-2 rounded-xl border border-slate-200/90 bg-slate-50/80 p-2.5 sm:p-3 text-xs">
      <div className="space-y-1">
        <div className="flex items-center justify-between text-[11px] font-medium text-slate-600">
          <span>Passphrase length</span>
          <span className="font-semibold text-slate-800">{label}</span>
        </div>
        <div className="grid grid-cols-4 gap-1 sm:gap-1.5" aria-hidden="true">
          {[1, 2, 3, 4].map((segment) => (
            <div key={segment} className={`h-1.5 rounded-full ${segment <= segments ? color : 'bg-slate-200'}`} />
          ))}
        </div>
      </div>
      <div className="flex items-center gap-1.5 text-[11px] text-slate-600">
        {checks.length ? <Check className="w-3.5 h-3.5 text-emerald-600 shrink-0" /> : <X className="w-3.5 h-3.5 text-slate-400 shrink-0" />}
        <span>Use 15–256 characters. Passphrases and password managers are supported.</span>
      </div>
      {checks.common && <p className="text-[11px] text-amber-700">Choose a less common password. A breached-password check runs when you submit.</p>}
    </div>
  );
};
