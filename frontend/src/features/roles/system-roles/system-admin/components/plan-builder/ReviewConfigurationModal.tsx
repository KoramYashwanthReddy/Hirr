import React from 'react';
import { X, AlertTriangle, Info } from 'lucide-react';
import { PlanConfigurationReview } from '../../types/system-admin-plan-builder.types';

export interface ReviewConfigurationModalProps {
  review: PlanConfigurationReview | null;
  saving: boolean;
  onClose: () => void;
  onConfirm: () => void;
}

export const ReviewConfigurationModal: React.FC<ReviewConfigurationModalProps> = ({
  review,
  saving,
  onClose,
  onConfirm,
}) => {
  if (!review) return null;
  const hasErrors = review.validationErrors && review.validationErrors.length > 0;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-2 sm:p-5" role="dialog" aria-modal="true" aria-labelledby="review-config-title">
      <div className="w-full h-full max-w-6xl rounded-2xl bg-white border border-slate-200 shadow-2xl overflow-hidden flex flex-col">
        <div className="flex items-center justify-between px-5 py-4 border-b border-slate-100">
          <h2 id="review-config-title" className="text-sm font-bold text-slate-900">
            Review Proposed Plan Configuration ({review.planName})
          </h2>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-5 overflow-y-auto space-y-4 text-xs">
          {hasErrors && (
            <div className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 space-y-1">
              <div className="font-bold flex items-center gap-1.5"><AlertTriangle className="w-4 h-4" /> Dependency &amp; Validation Errors</div>
              <ul className="list-disc pl-5 space-y-0.5">
                {review.validationErrors.map((err, i) => <li key={i}>{err}</li>)}
              </ul>
            </div>
          )}

          {review.subscribersImpactNotice && (
            <div className="p-3.5 rounded-xl bg-blue-50 border border-blue-200 text-blue-900 flex items-start gap-2">
              <Info className="w-4 h-4 text-blue-600 shrink-0 mt-0.5" />
              <span>{review.subscribersImpactNotice}</span>
            </div>
          )}

          <div>
            <h3 className="text-[11px] font-bold uppercase tracking-wider text-slate-500 mb-2">
              Proposed Feature Differences ({review.totalChanges})
            </h3>
            {review.changes.length === 0 ? (
              <p className="text-slate-500 py-4 text-center">No effective differences detected.</p>
            ) : (
              <div className="overflow-x-auto border border-slate-200 rounded-xl">
                <table className="w-full text-left text-xs">
                  <thead className="bg-slate-50 text-slate-500 uppercase text-[10px]">
                    <tr>
                      <th className="py-2.5 px-3">Feature</th>
                      <th className="py-2.5 px-3">Change Type</th>
                      <th className="py-2.5 px-3">Current Saved Value</th>
                      <th className="py-2.5 px-3">Proposed New Value</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {review.changes.map((c) => (
                      <tr key={c.featureKey}>
                        <td className="py-2.5 px-3 font-semibold text-slate-900">{c.displayName} <span className="block text-[10px] font-mono text-slate-400">{c.featureKey}</span></td>
                        <td className="py-2.5 px-3 font-mono text-blue-700 font-bold">{c.changeType}</td>
                        <td className="py-2.5 px-3 font-mono text-slate-500">{c.currentValue || '—'}</td>
                        <td className="py-2.5 px-3 font-mono font-bold text-emerald-700">{c.proposedValue || '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>

        <div className="px-5 py-4 border-t border-slate-100 bg-slate-50 flex justify-end gap-2">
          <button type="button" onClick={onClose} className="px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-slate-700 text-xs font-semibold hover:bg-slate-50 cursor-pointer">
            Cancel
          </button>
          <button type="button" disabled={saving || hasErrors} onClick={onConfirm} className="px-4 py-2 rounded-xl bg-emerald-600 text-white text-xs font-bold hover:bg-emerald-700 disabled:opacity-50 cursor-pointer">
            {saving ? 'Saving…' : 'Commit & Save Configuration'}
          </button>
        </div>
      </div>
    </div>
  );
};
