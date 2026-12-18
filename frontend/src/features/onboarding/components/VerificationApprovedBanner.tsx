import React from 'react';
import { Sparkles } from 'lucide-react';

interface Props {
  planName?: string;
  userRole?: string;
  onViewLicense: () => void;
  onConfigurePlan: () => void;
  onEnterWorkspace: () => void;
}

export const VerificationApprovedBanner: React.FC<Props> = ({
  planName,
  userRole,
  onViewLicense,
  onConfigurePlan,
  onEnterWorkspace,
}) => (
  <div className="p-4 sm:p-5 rounded-2xl bg-gradient-to-r from-emerald-600 via-teal-600 to-emerald-700 text-white shadow-lg flex flex-col md:flex-row md:items-center justify-between gap-4">
    <div className="flex items-center gap-3.5">
      <div className="w-11 h-11 rounded-xl bg-white/20 backdrop-blur-xs flex items-center justify-center shrink-0 border border-white/30">
        <span className="text-xl">🎉</span>
      </div>
      <div className="space-y-0.5">
        <div className="flex items-center gap-2">
          <span className="text-[10px] font-mono font-bold uppercase tracking-widest text-emerald-200">
            Enterprise Trust Authority
          </span>
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-white text-emerald-800">
            100% Certified
          </span>
        </div>
        <h3 className="font-display font-bold text-base text-white">
          Compliance Verification Complete — Workspace Unlocked!
        </h3>
        <p className="text-xs text-emerald-100 leading-relaxed">
          Your enterprise platform license is active with role-based seat allocation ({planName || 'Enterprise Tier'}).
        </p>
      </div>
    </div>
    <div className="flex items-center gap-2.5 shrink-0">
      <button type="button" onClick={onViewLicense} className="px-4 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/20 text-white border border-white/30 transition-all cursor-pointer">
        View License &amp; Seats
      </button>
      <button type="button" onClick={onConfigurePlan} className="px-4 py-2 rounded-xl text-xs font-semibold bg-white/20 hover:bg-white/30 text-white border border-white/40 transition-all cursor-pointer flex items-center gap-1.5">
        <Sparkles size={13} className="text-amber-300" />
        <span>Configure Plan &amp; Role</span>
      </button>
      <button type="button" onClick={onEnterWorkspace} className="px-5 py-2 rounded-xl text-xs font-bold bg-white text-emerald-950 hover:bg-emerald-50 shadow-md transition-all cursor-pointer">
        Enter {userRole ? userRole.replace(/_/g, ' ') : 'Company'} Workspace &rarr;
      </button>
    </div>
  </div>
);
