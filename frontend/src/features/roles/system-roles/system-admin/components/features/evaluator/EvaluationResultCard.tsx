import React from 'react';
import { CheckCircle2, XCircle, Activity, Info } from 'lucide-react';
import { FeatureEvaluationResult } from '../../../types/system-admin-features.types';

export const EvaluationResultCard: React.FC<{ result: FeatureEvaluationResult | null; error?: string | null }> = ({ result, error }) => {
  if (error) {
    return <p role="alert" className="rounded-2xl border border-rose-200 bg-rose-50 p-4 text-xs text-rose-800">{error}</p>;
  }
  if (!result) return null;

  return (
    <div className={`p-6 rounded-2xl border shadow-xs animate-in fade-in duration-200 ${
      result.enabled ? 'bg-emerald-50/60 border-emerald-200' : 'bg-rose-50/60 border-rose-200'
    }`}>
      <div className="flex items-center justify-between pb-4 border-b border-slate-200/60">
        <div className="flex items-center gap-3">
          {result.enabled ? (
            <CheckCircle2 className="w-6 h-6 text-emerald-600 shrink-0" />
          ) : (
            <XCircle className="w-6 h-6 text-rose-600 shrink-0" />
          )}
          <div>
            <div className="text-base font-bold text-slate-900 font-space-grotesk">
              Resolution: Flag evaluates to {result.enabled ? 'ENABLED (TRUE)' : 'DISABLED (FALSE)'}
            </div>
            <div className="font-mono text-xs text-slate-500 mt-0.5">
              Key: {result.featureKey} • Env: {result.environmentKey || '—'}
            </div>
          </div>
        </div>

        <span className={`px-3 py-1 rounded-full text-xs font-bold uppercase tracking-wider ${
          result.enabled ? 'bg-emerald-600 text-white' : 'bg-rose-600 text-white'
        }`}>
          {result.reasonCode || 'DEFAULT'}
        </span>
      </div>

      <div className="mt-4 grid grid-cols-1 md:grid-cols-3 gap-4 text-xs">
        <div className="bg-white/80 p-3.5 rounded-xl border border-slate-200/60">
          <span className="text-slate-500 font-medium block">Reason Statement</span>
          <span className="font-semibold text-slate-800 mt-1 block">{result.reason || 'Standard evaluation pass.'}</span>
        </div>

        <div className="bg-white/80 p-3.5 rounded-xl border border-slate-200/60">
          <span className="text-slate-500 font-medium block">Matched Targeting Rule</span>
          <span className="font-mono font-bold text-slate-800 mt-1 block">
            {result.matchedRuleName ? `${result.matchedRuleName} (#${result.matchedRuleId})` : 'None (Fell through to rollout)'}
          </span>
        </div>

        <div className="bg-white/80 p-3.5 rounded-xl border border-slate-200/60">
          <span className="text-slate-500 font-medium block">Rollout Allocation Bucket</span>
          <span className="font-mono font-bold text-slate-800 mt-1 block">
            {result.rolloutBucket !== undefined ? `Bucket #${result.rolloutBucket} (${result.rolloutPercentage}%)` : 'Not bucketed'}
          </span>
        </div>
      </div>
    </div>
  );
};
