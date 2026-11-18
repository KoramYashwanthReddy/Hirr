import React from 'react';
import { Building2, ShieldCheck } from 'lucide-react';

interface RoleActivationHeaderProps {
  companyName?: string;
  targetRole?: string;
  currentStep: number;
}

export const RoleActivationHeader: React.FC<RoleActivationHeaderProps> = ({
  companyName = 'Hirr Enterprise Workspace',
  targetRole = 'MEMBER',
  currentStep,
}) => {
  return (
    <header className="w-full bg-white border-b border-slate-200/80 px-4 sm:px-8 py-3.5 flex flex-wrap items-center justify-between gap-4 sticky top-0 z-20">
      <div className="flex items-center gap-3">
        <a href="/" className="font-bold text-lg font-display tracking-tight text-slate-900 flex items-center gap-1.5">
          <span>Hirr</span>
          <span className="text-[10px] uppercase font-bold tracking-widest px-1.5 py-0.5 rounded bg-slate-900 text-white">
            Enterprise
          </span>
        </a>
        <span className="text-slate-300">|</span>
        <div className="flex items-center gap-1.5 text-xs font-semibold text-slate-600 bg-slate-50 border border-slate-200 px-2.5 py-1 rounded-md">
          <Building2 className="w-3.5 h-3.5 text-slate-500" />
          <span>{companyName}</span>
        </div>
      </div>

      <div className="flex items-center gap-4">
        <div className="hidden sm:flex items-center gap-1.5 text-xs text-emerald-700 bg-emerald-50 border border-emerald-200 px-2.5 py-1 rounded-md font-medium">
          <ShieldCheck className="w-3.5 h-3.5 text-emerald-600" />
          <span>256-Bit Encrypted Activation</span>
        </div>
        <div className="text-xs font-bold px-2 py-0.5 rounded bg-blue-50 text-blue-700 border border-blue-200 uppercase">
          Step {currentStep} of 4 &bull; {targetRole}
        </div>
      </div>
    </header>
  );
};
