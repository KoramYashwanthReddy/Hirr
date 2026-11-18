import React from 'react';
import { AlertTriangle, AlertCircle, ArrowRight } from 'lucide-react';
import { VerificationCorrectionItem, VerificationTabKey } from '../types/onboarding.types';

interface BannersProps {
  corrections: VerificationCorrectionItem[];
  onNavigateTab: (tab: VerificationTabKey) => void;
}

export const VerificationBanners: React.FC<BannersProps> = ({ corrections, onNavigateTab }) => {
  const pendingCorrections = corrections.filter((c) => c.status === 'PENDING' || c.status === 'UNDER_REVIEW');

  if (pendingCorrections.length === 0) return null;

  return (
    <div className="rounded-2xl border border-amber-200 bg-amber-50/70 p-4 text-xs text-amber-900 space-y-2 shadow-2xs">
      <div className="flex items-center justify-between gap-3 flex-wrap">
        <div className="flex items-center gap-2 font-bold text-amber-950 text-sm">
          <AlertTriangle size={18} className="text-amber-600 shrink-0" />
          <span>Action Required: {pendingCorrections.length} Compliance Correction(s) Requested</span>
        </div>
        <button
          type="button"
          onClick={() => onNavigateTab('corrections')}
          className="inline-flex items-center gap-1.5 px-3 py-1 rounded-lg text-xs font-semibold bg-amber-600 hover:bg-amber-700 text-white transition-all cursor-pointer"
        >
          <span>Review Feedback</span>
          <ArrowRight size={13} />
        </button>
      </div>
      <p className="text-amber-800 leading-relaxed text-[11px]">
        The HirrApp compliance verification team has requested revisions or additional evidence before approving your workspace. Please review the items and provide corrected documents or clarifications.
      </p>
      <div className="space-y-1 pt-1">
        {pendingCorrections.slice(0, 2).map((item) => (
          <div key={item.id} className="p-2 rounded-lg bg-white/80 border border-amber-200 text-slate-800 flex items-start gap-2">
            <AlertCircle size={14} className="text-amber-600 shrink-0 mt-0.5" />
            <div className="text-[11px]">
              <strong>{item.title}</strong>
              {item.description && <span className="text-slate-600 ml-1.5">— {item.description}</span>}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
