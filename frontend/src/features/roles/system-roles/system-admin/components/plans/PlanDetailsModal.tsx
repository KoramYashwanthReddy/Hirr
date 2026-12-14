import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { X, Shield, Tag, CheckCircle2, MinusCircle } from 'lucide-react';
import { PlanDefinition } from '../../types/system-admin-billing.types';
import { PlanConfiguration } from '../../types/system-admin-plan-builder.types';
import { systemAdminPlanBuilderApi } from '../../api/system-admin-plan-builder.api';

interface Props {
  plan: PlanDefinition | null;
  onClose: () => void;
}

export const PlanDetailsModal: React.FC<Props> = ({ plan, onClose }) => {
  const [config, setConfig] = useState<PlanConfiguration | null>(null);
  const [loadingConfig, setLoadingConfig] = useState(false);

  useEffect(() => {
    if (!plan) { setConfig(null); return; }
    let active = true;
    setLoadingConfig(true);
    systemAdminPlanBuilderApi.getPlanConfiguration(plan.id)
      .then((res) => { if (active) setConfig(res); })
      .catch(() => { if (active) setConfig(null); })
      .finally(() => { if (active) setLoadingConfig(false); });
    return () => { active = false; };
  }, [plan]);

  if (!plan) return null;
  const activeVer = plan.activeVersion;
  const enabledFeatures = config?.features.filter((f) => f.enabled) ?? [];
  const disabledFeatures = config?.features.filter((f) => !f.enabled) ?? [];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-2 sm:p-5 bg-slate-900/60 backdrop-blur-xs" role="dialog" aria-modal="true">
      <div className="relative w-full h-full max-w-6xl bg-white rounded-2xl shadow-2xl border border-slate-200 overflow-hidden flex flex-col">
        <div className="flex items-center justify-between p-4 border-b border-slate-100">
          <div className="flex items-center gap-2">
            <Tag className="w-5 h-5 text-blue-600" />
            <h2 className="text-base font-bold text-slate-900">{plan.name}</h2>
          </div>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-1 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-6 space-y-4 flex-1 overflow-y-auto text-xs">
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 p-3.5 bg-blue-50/60 rounded-xl border border-blue-100">
            <div>
              <p className="text-[10px] font-mono uppercase text-blue-600 font-bold">Plan Code</p>
              <p className="font-bold text-slate-900 font-mono mt-0.5">{plan.code}</p>
            </div>
            <div>
              <p className="text-[10px] font-mono uppercase text-slate-400 font-bold">Audience</p>
              <p className="font-semibold text-slate-800 mt-0.5">{plan.audience}</p>
            </div>
            <div>
              <p className="text-[10px] font-mono uppercase text-slate-400 font-bold">Status</p>
              <p className="font-bold text-slate-900 mt-0.5">{plan.status}</p>
            </div>
            <div>
              <p className="text-[10px] font-mono uppercase text-slate-400 font-bold">Version</p>
              <p className="font-mono font-bold text-slate-900 mt-0.5">v{plan.currentVersionNumber || 1}</p>
            </div>
          </div>

          <div>
            <h4 className="font-bold text-slate-700 uppercase tracking-wider">Description</h4>
            <p className="text-slate-600 mt-1 leading-relaxed">{plan.description || 'No description configured.'}</p>
          </div>

          {activeVer && (
            <div className="space-y-2 pt-3 border-t border-slate-100">
              <h4 className="font-bold text-slate-700 uppercase tracking-wider flex items-center gap-1.5">
                <Shield className="w-3.5 h-3.5 text-emerald-600" /> Active Commercial Version (v{activeVer.versionNumber})
              </h4>
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 bg-slate-50 p-3 rounded-xl border border-slate-100">
                <div><span className="text-slate-400">Price</span><p className="font-bold text-slate-900 mt-0.5">{activeVer.currency} {activeVer.price} / {activeVer.billingInterval}</p></div>
                <div><span className="text-slate-400">Trial</span><p className="font-bold text-slate-900 mt-0.5">{activeVer.trialPeriodDays} Days</p></div>
                <div><span className="text-slate-400">Status</span><p className="font-bold text-emerald-700 mt-0.5">{activeVer.status}</p></div>
                <div><span className="text-slate-400">Updated By</span><p className="font-mono text-slate-700 mt-0.5 truncate">{config?.updatedBy || 'System'}</p></div>
              </div>
            </div>
          )}

          <div className="pt-3 border-t border-slate-100 space-y-2">
            <h4 className="font-bold text-slate-700 uppercase tracking-wider">
              Configured Entitlements &amp; Quotas ({loadingConfig ? '…' : `${enabledFeatures.length} enabled / ${config?.features.length ?? 0} total`})
            </h4>
            {loadingConfig ? (
              <p className="text-slate-400 py-3">Loading feature entitlements…</p>
            ) : !config || config.features.length === 0 ? (
              <p className="text-slate-400 py-2">No catalog features linked to this plan audience yet.</p>
            ) : (
              <div className="space-y-1.5">
                {enabledFeatures.map((f) => (
                  <div key={f.featureKey} className="flex items-center justify-between p-2.5 rounded-lg bg-emerald-50/50 border border-emerald-200/70">
                    <div className="flex items-center gap-2 min-w-0">
                      <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
                      <div className="truncate">
                        <p className="font-semibold text-slate-900 truncate">{f.displayName}</p>
                        <p className="text-[10px] font-mono text-slate-500">{f.featureKey} · {f.category}</p>
                      </div>
                    </div>
                    <span className="font-mono font-bold text-emerald-800 shrink-0">
                      {f.entitlementType === 'NUMERIC_LIMIT' ? (f.isUnlimited ? 'Unlimited' : `${f.numericLimit ?? 0} ${f.usageMetricUnit || ''}`) : 'Included'}
                    </span>
                  </div>
                ))}
                {disabledFeatures.map((f) => (
                  <div key={f.featureKey} className="flex items-center justify-between p-2 rounded-lg bg-slate-50 border border-slate-100 text-slate-400">
                    <div className="flex items-center gap-2 truncate"><MinusCircle className="w-3.5 h-3.5 shrink-0" /><span className="truncate">{f.displayName}</span></div>
                    <span className="font-mono text-[10px]">Excluded</span>
                  </div>
                ))}
              </div>
            )}
          </div>

          {plan.allVersions && plan.allVersions.length > 0 && (
            <div className="pt-3 border-t border-slate-100">
              <h4 className="font-bold text-slate-700 uppercase tracking-wider mb-2">Version History ({plan.allVersions.length})</h4>
              <div className="space-y-1.5">
                {plan.allVersions.map((v) => (
                  <div key={v.id} className="flex items-center justify-between p-2 rounded-lg bg-slate-50 border border-slate-100">
                    <span className="font-mono font-semibold text-slate-700">v{v.versionNumber} ({v.name})</span>
                    <span className="text-[11px] font-mono text-slate-500">{v.currency} {v.price} · {v.status}</span>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>

        <div className="p-4 bg-slate-50 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Link to="/system-admin/subscriptions/publishing" onClick={onClose} className="px-3 py-1.5 rounded-xl text-xs font-semibold bg-blue-50 text-blue-700 hover:bg-blue-100">Plan Publishing</Link>
            <Link to={`/system-admin/subscriptions/plan-builder?planId=${plan.id}`} onClick={onClose} className="px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-200/70 text-slate-700 hover:bg-slate-200">Configure in Plan Builder</Link>
          </div>
          <button type="button" onClick={onClose} className="px-4 py-1.5 rounded-xl text-xs font-semibold bg-slate-800 text-white hover:bg-slate-900 cursor-pointer">Close</button>
        </div>
      </div>
    </div>
  );
};
