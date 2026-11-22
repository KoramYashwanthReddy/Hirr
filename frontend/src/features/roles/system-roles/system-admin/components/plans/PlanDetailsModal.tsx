import React from 'react';
import { X, CheckCircle2, Shield, Calendar, Tag } from 'lucide-react';
import { PlanDefinition } from '../../types/system-admin-billing.types';

interface Props {
  plan: PlanDefinition | null;
  onClose: () => void;
}

export const PlanDetailsModal: React.FC<Props> = ({ plan, onClose }) => {
  if (!plan) return null;
  const activeVer = plan.activeVersion;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-xs">
      <div className="relative w-full max-w-lg bg-white rounded-2xl shadow-xl border border-slate-200 overflow-hidden animate-in fade-in zoom-in-95 duration-150">
        <div className="flex items-center justify-between p-4 border-b border-slate-100">
          <div className="flex items-center gap-2">
            <Tag className="w-5 h-5 text-blue-600" />
            <h2 className="text-base font-bold text-slate-900">{plan.name}</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-5 space-y-4 max-h-[75vh] overflow-y-auto">
          <div className="flex items-center justify-between p-3.5 bg-blue-50/60 rounded-xl border border-blue-100">
            <div>
              <p className="text-[10px] font-mono uppercase text-blue-600 font-bold">Plan Code</p>
              <p className="text-sm font-bold text-slate-900 font-mono mt-0.5">{plan.code}</p>
            </div>
            <div className="text-right">
              <p className="text-[10px] font-mono uppercase text-slate-400 font-bold">Target Audience</p>
              <p className="text-sm font-semibold text-slate-800 mt-0.5">{plan.audience}</p>
            </div>
          </div>

          <div>
            <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider">Description</h4>
            <p className="text-xs text-slate-600 mt-1 leading-relaxed">
              {plan.description || 'Enterprise platform subscription.'}
            </p>
          </div>

          {activeVer && (
            <div className="space-y-3 pt-3 border-t border-slate-100">
              <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider flex items-center gap-1.5">
                <Shield className="w-3.5 h-3.5 text-emerald-600" /> Active Version (v{activeVer.versionNumber})
              </h4>
              <div className="grid grid-cols-2 gap-3 text-xs bg-slate-50 p-3 rounded-xl border border-slate-100">
                <div>
                  <span className="text-slate-400">Commercial Price:</span>
                  <p className="font-bold text-slate-900 mt-0.5">
                    {activeVer.currency} {activeVer.price} / {activeVer.billingInterval}
                  </p>
                </div>
                <div>
                  <span className="text-slate-400">Trial Period:</span>
                  <p className="font-bold text-slate-900 mt-0.5">{activeVer.trialPeriodDays} Days</p>
                </div>
                <div>
                  <span className="text-slate-400">Published Status:</span>
                  <p className="font-bold text-emerald-700 mt-0.5">{activeVer.status}</p>
                </div>
                <div>
                  <span className="text-slate-400">Published At:</span>
                  <p className="font-mono text-slate-700 mt-0.5">
                    {activeVer.publishedAt ? new Date(activeVer.publishedAt).toLocaleDateString() : 'Active'}
                  </p>
                </div>
              </div>
            </div>
          )}

          {plan.allVersions && plan.allVersions.length > 0 && (
            <div className="pt-3 border-t border-slate-100">
              <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider mb-2">Version History</h4>
              <div className="space-y-1.5">
                {plan.allVersions.map((v) => (
                  <div
                    key={v.id}
                    className="flex items-center justify-between p-2 rounded-lg bg-slate-50 text-xs border border-slate-100"
                  >
                    <span className="font-mono font-semibold text-slate-700">v{v.versionNumber} ({v.name})</span>
                    <span className="text-[11px] font-mono text-slate-500">
                      {v.currency} {v.price} · {v.status}
                    </span>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>

        <div className="p-4 bg-slate-50 border-t border-slate-100 flex justify-end">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl text-xs font-semibold bg-white border border-slate-200 text-slate-700 hover:bg-slate-100 shadow-xs"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};
