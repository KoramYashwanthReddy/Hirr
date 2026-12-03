import React from 'react';
import { CheckCircle2, ArrowRight } from 'lucide-react';
import { DynamicPlan } from '../../api/post-verification.api';
import { ROLES_CATALOG } from './ActivationRoleStep';

interface ActivationCompleteStepProps {
  caseId: string;
  companyName: string;
  selectedPlan: DynamicPlan | null;
  billingInterval: 'MONTHLY' | 'ANNUAL';
  selectedRole: string;
  finalWorkspaceUrl: string;
  onNavigate: () => void;
}

export const ActivationCompleteStep: React.FC<ActivationCompleteStepProps> = ({
  caseId,
  companyName,
  selectedPlan,
  billingInterval,
  selectedRole,
  finalWorkspaceUrl,
  onNavigate,
}) => {
  const roleMeta = ROLES_CATALOG.find((r) => r.role === selectedRole);

  return (
    <div className="space-y-6 text-center py-4 animate-in fade-in zoom-in-95 duration-200">
      <div className="w-16 h-16 mx-auto rounded-3xl bg-emerald-50 text-emerald-600 border border-emerald-200 flex items-center justify-center shadow-lg">
        <CheckCircle2 size={36} strokeWidth={2.5} />
      </div>

      <div className="space-y-1.5 max-w-lg mx-auto">
        <span className="text-[10px] font-mono font-bold tracking-widest text-emerald-700 uppercase bg-emerald-50 px-3 py-1 rounded-full border border-emerald-200">
          Ready for Production Workflows
        </span>
        <h3 className="text-2xl font-black font-display text-zinc-950">
          Enterprise Onboarding Complete!
        </h3>
        <p className="text-xs text-zinc-600 leading-relaxed">
          Your platform license is fully activated, enterprise role configured, and password secured with Argon2id encryption.
        </p>
      </div>

      <div className="max-w-md mx-auto bg-white p-5 rounded-2xl border border-zinc-200 shadow-sm text-left space-y-3">
        <div className="flex items-center justify-between border-b border-zinc-100 pb-2">
          <span className="text-xs font-bold text-zinc-900 font-display">Activation Dossier</span>
          <span className="text-[10px] font-mono text-zinc-500">{caseId}</span>
        </div>

        <div className="space-y-2 text-xs">
          <div className="flex justify-between">
            <span className="text-zinc-500">Company:</span>
            <span className="font-bold text-zinc-900">{companyName}</span>
          </div>
          <div className="flex justify-between">
            <span className="text-zinc-500">Selected Plan:</span>
            <span className="font-bold text-blue-700">{selectedPlan?.name || 'Enterprise'} ({billingInterval})</span>
          </div>
          <div className="flex justify-between">
            <span className="text-zinc-500">Assigned Role:</span>
            <span className="font-bold text-emerald-700">
              {roleMeta?.displayName || selectedRole}
            </span>
          </div>
          <div className="flex justify-between">
            <span className="text-zinc-500">Security Credential:</span>
            <span className="font-bold text-zinc-700">Argon2id Salted &amp; Verified</span>
          </div>
          <div className="flex justify-between">
            <span className="text-zinc-500">Destination Workspace:</span>
            <span className="font-mono text-blue-600 truncate max-w-[200px]">{finalWorkspaceUrl}</span>
          </div>
        </div>
      </div>

      <div className="pt-2 max-w-md mx-auto">
        <button
          type="button"
          onClick={onNavigate}
          className="w-full inline-flex items-center justify-center gap-2 py-3.5 px-6 rounded-2xl text-xs font-bold text-white bg-gradient-to-r from-emerald-600 to-teal-700 hover:from-emerald-700 hover:to-teal-800 shadow-lg shadow-emerald-700/20 active:scale-[0.98] transition-all cursor-pointer"
        >
          <span>
            Enter {roleMeta?.displayName || 'Role'} Workspace
          </span>
          <ArrowRight size={15} />
        </button>
      </div>
    </div>
  );
};
