import React from 'react';
import { X, CheckCircle2, MinusCircle } from 'lucide-react';
import { PlanConfiguration, PlanFeatureConfigItem } from '../../types/system-admin-plan-builder.types';

export interface PlanFeatureExplanationModalProps {
  isOpen: boolean;
  config: PlanConfiguration;
  features: PlanFeatureConfigItem[];
  onClose: () => void;
}

export const PlanFeatureExplanationModal: React.FC<PlanFeatureExplanationModalProps> = ({
  isOpen,
  config,
  features,
  onClose,
}) => {
  if (!isOpen) return null;
  const enabled = features.filter((f) => f.enabled);

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs p-2 sm:p-5 flex items-center justify-center" role="dialog" aria-modal="true" aria-labelledby="plan-exp-title">
      <div className="w-full h-full max-w-5xl rounded-2xl bg-white border border-slate-200 shadow-2xl overflow-hidden flex flex-col">
        <div className="flex items-center justify-between px-6 py-4 border-b border-slate-200 shrink-0">
          <div>
            <h2 id="plan-exp-title" className="text-base font-bold text-slate-900">
              {config.planName} — Full Feature &amp; Quota Explanations
            </h2>
            <p className="text-xs text-slate-500">
              {enabled.length} included feature(s) · {config.currency} {Number(config.price || 0).toLocaleString('en-IN')}/{config.billingInterval.toLowerCase()} · v{config.currentVersionNumber || config.version}
            </p>
          </div>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-6 space-y-3 text-xs">
          {features.length === 0 ? (
            <p className="text-center text-slate-400 py-8">No catalog features available for this plan.</p>
          ) : (
            features.map((f) => (
              <div key={f.featureKey} className={`p-4 rounded-xl border space-y-1.5 ${f.enabled ? 'bg-white border-slate-200' : 'bg-slate-50/70 border-slate-100 opacity-70'}`}>
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-bold text-slate-900 text-sm">{f.displayName}</span>
                      {f.isMandatory && <span className="px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 text-[9px] font-bold">MANDATORY</span>}
                    </div>
                    <p className="text-[11px] font-mono text-slate-400">{f.featureKey} · {f.category.replace(/_/g, ' ')} · {f.entitlementType}</p>
                  </div>
                  <span className={`px-2.5 py-1 rounded-full text-[11px] font-bold inline-flex items-center gap-1 shrink-0 ${f.enabled ? 'bg-emerald-50 text-emerald-700 border border-emerald-200' : 'bg-slate-100 text-slate-500 border border-slate-200'}`}>
                    {f.enabled ? <CheckCircle2 className="w-3.5 h-3.5" /> : <MinusCircle className="w-3.5 h-3.5" />}
                    {f.enabled ? (f.entitlementType === 'NUMERIC_LIMIT' ? (f.isUnlimited ? 'Unlimited' : `${f.numericLimit ?? 0} ${f.usageMetricUnit || ''}`.trim()) : 'Included') : 'Not Included'}
                  </span>
                </div>
                {f.description && <p className="text-slate-600 leading-relaxed">{f.description}</p>}
                {((f.dependencies && f.dependencies.length > 0) || f.usageMetricKey) && (
                  <div className="flex flex-wrap gap-2 pt-1 text-[10px] font-mono">
                    {f.usageMetricKey && <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-600">Usage Metric: {f.usageMetricKey}</span>}
                    {f.dependencies?.map((dep) => <span key={dep} className="px-2 py-0.5 rounded bg-blue-50 text-blue-700">Requires: {dep}</span>)}
                  </div>
                )}
              </div>
            ))
          )}
        </div>

        <div className="px-6 py-3.5 border-t border-slate-200 bg-slate-50 flex justify-end shrink-0">
          <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl bg-slate-900 text-white text-xs font-bold hover:bg-slate-800 cursor-pointer">
            Close
          </button>
        </div>
      </div>
    </div>
  );
};
