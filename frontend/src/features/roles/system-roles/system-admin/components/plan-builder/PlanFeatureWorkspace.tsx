import React, { useEffect, useMemo, useState } from 'react';
import { History, Save, Search, CheckSquare, Square, RotateCcw, Pencil, X, Check, Info } from 'lucide-react';
import { PlanConfiguration, PlanFeatureConfigItem } from '../../types/system-admin-plan-builder.types';
import { PlanFeatureExplanationModal } from './PlanFeatureExplanationModal';

export interface PlanFeatureWorkspaceProps {
  config: PlanConfiguration;
  features: PlanFeatureConfigItem[];
  dirtyCount: number;
  saving: boolean;
  onUpdateFeature: (featureKey: string, patch: Partial<PlanFeatureConfigItem>) => void;
  onBatchToggle: (featureKeys: string[], enabled: boolean) => void;
  onReset: () => void;
  onReview: () => void;
  onSaveDraft: (notes: string) => void;
  onOpenGovernance: () => void;
}

export const PlanFeatureWorkspace: React.FC<PlanFeatureWorkspaceProps> = ({
  config,
  features,
  dirtyCount,
  saving,
  onUpdateFeature,
  onBatchToggle,
  onReset,
  onReview,
  onSaveDraft,
  onOpenGovernance,
}) => {
  const [isEditing, setIsEditing] = useState(false);
  const [detailsOpen, setDetailsOpen] = useState(false);
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('');
  const [entitlement, setEntitlement] = useState('');

  useEffect(() => {
    setIsEditing(false);
  }, [config.planId, config.updatedAt]);

  const includedFeatures = useMemo(() => features.filter((f) => f.enabled), [features]);
  const categories = useMemo(() => Array.from(new Set(features.map((f) => f.category))).sort(), [features]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return features.filter((f) => {
      if (category && f.category !== category) return false;
      if (entitlement && f.entitlementType !== entitlement) return false;
      if (q && !f.featureKey.toLowerCase().includes(q) && !f.displayName.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [features, search, category, entitlement]);

  const grouped = useMemo(() => {
    const map = new Map<string, PlanFeatureConfigItem[]>();
    filtered.forEach((f) => {
      const list = map.get(f.category) || [];
      list.push(f);
      map.set(f.category, list);
    });
    return Array.from(map.entries());
  }, [filtered]);

  const handleCancelEdit = () => {
    onReset();
    setIsEditing(false);
  };

  if (!isEditing) {
    return (
      <>
        <div className="p-6 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-5">
          <div className="flex flex-col lg:flex-row lg:items-start justify-between gap-4 pb-5 border-b border-slate-100">
            <div className="space-y-1.5">
              <div className="flex flex-wrap items-center gap-2">
                <span className="px-2 py-0.5 rounded-md text-[10px] font-mono font-bold bg-blue-50 text-blue-700 border border-blue-200">{config.audience}</span>
                <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">{config.status}</span>
                <span className="text-[11px] font-mono text-slate-400">v{config.currentVersionNumber || config.version}</span>
              </div>
              <h2 className="text-xl font-bold text-slate-900">{config.planName}</h2>
              <p className="text-xs text-slate-500">{config.description || 'No description configured.'}</p>
              <div className="pt-2 flex items-baseline gap-1.5">
                <span className="text-3xl font-black text-slate-900">
                  {config.currency} {Number(config.price || 0).toLocaleString('en-IN')}
                </span>
                <span className="text-xs text-slate-500">/ {config.billingInterval.toLowerCase()}</span>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <button type="button" onClick={() => setDetailsOpen(true)} className="px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer flex items-center gap-1.5">
                <Info className="w-3.5 h-3.5 text-blue-600" /> More Details ({includedFeatures.length})
              </button>
              <button type="button" onClick={onOpenGovernance} className="px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer flex items-center gap-1.5">
                <History className="w-3.5 h-3.5 text-slate-600" /> Version History
              </button>
              <button type="button" onClick={() => setIsEditing(true)} className="px-4 py-2 rounded-xl bg-blue-600 text-white text-xs font-bold hover:bg-blue-700 cursor-pointer flex items-center gap-1.5 shadow-xs">
                <Pencil className="w-3.5 h-3.5" /> Edit Plan Features
              </button>
            </div>
          </div>

          {includedFeatures.length === 0 ? (
            <p className="text-xs text-slate-500 py-4">No features are currently enabled on this plan. Click &ldquo;Edit Plan Features&rdquo; to configure.</p>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-x-8 gap-y-2.5">
              {includedFeatures.map((f) => (
                <div key={f.featureKey} className="flex items-center justify-between gap-3 py-1 text-xs">
                  <div className="flex items-center gap-2.5 min-w-0">
                    <Check className="w-4 h-4 text-blue-600 shrink-0" />
                    <span className="text-slate-800 font-medium truncate">{f.displayName}</span>
                  </div>
                  {f.entitlementType === 'NUMERIC_LIMIT' && (
                    <span className="font-mono text-[11px] font-bold text-slate-700 shrink-0">
                      {f.isUnlimited ? 'Unlimited' : `${f.numericLimit ?? 0} ${f.usageMetricUnit || ''}`.trim()}
                    </span>
                  )}
                </div>
              ))}
            </div>
          )}

          <div className="pt-3 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-400 font-mono">
            <span>Code: {config.planCode}</span>
            <span>
              {config.updatedAt ? `Updated ${config.updatedAt.slice(0, 16).replace('T', ' ')}` : ''}
              {config.updatedBy ? ` by ${config.updatedBy}` : ''}
            </span>
          </div>
        </div>
        <PlanFeatureExplanationModal isOpen={detailsOpen} config={config} features={features} onClose={() => setDetailsOpen(false)} />
      </>
    );
  }

  return (
    <div className="space-y-4">
      <div className="p-4 rounded-2xl bg-white border border-blue-200 shadow-xs flex flex-col lg:flex-row lg:items-center justify-between gap-3">
        <div>
          <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-blue-600 text-white uppercase">Editing Mode</span>
          <h2 className="text-base font-bold text-slate-900 mt-1">{config.planName} ({config.planCode})</h2>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <button type="button" onClick={handleCancelEdit} className="px-3 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer flex items-center gap-1.5">
            <X className="w-3.5 h-3.5" /> Cancel Edit
          </button>
          <button type="button" disabled={saving} onClick={() => onSaveDraft('Draft snapshot from Plan Builder')} className="px-3 py-2 rounded-xl bg-slate-900 text-white text-xs font-semibold hover:bg-slate-800 disabled:opacity-60 cursor-pointer flex items-center gap-1.5">
            <Save className="w-3.5 h-3.5" /> Save Draft Version
          </button>
        </div>
      </div>

      {dirtyCount > 0 && (
        <div className="sticky top-3 z-20 p-3.5 rounded-2xl bg-slate-900 text-white shadow-lg flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs">
          <span><strong>Unsaved Changes:</strong> {dirtyCount} modification(s) pending for <strong>{config.planName}</strong>.</span>
          <div className="flex items-center gap-2">
            <button type="button" onClick={onReset} className="px-3 py-1.5 rounded-lg border border-slate-600 text-slate-200 hover:bg-slate-800 cursor-pointer flex items-center gap-1">
              <RotateCcw className="w-3.5 h-3.5" /> Discard
            </button>
            <button type="button" onClick={onReview} className="px-3.5 py-1.5 rounded-lg bg-emerald-600 text-white font-bold hover:bg-emerald-700 cursor-pointer">
              Review &amp; Save Configuration
            </button>
          </div>
        </div>
      )}

      <div className="p-3.5 rounded-2xl bg-white border border-slate-200/80 flex flex-wrap items-center gap-2.5 text-xs">
        <div className="relative flex-1 min-w-52">
          <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input type="text" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search features by key or name..." className="w-full pl-8 pr-3 py-2 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-600" />
        </div>
        <select value={category} onChange={(e) => setCategory(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 bg-white">
          <option value="">All Categories ({categories.length})</option>
          {categories.map((c) => <option key={c} value={c}>{c.replace(/_/g, ' ')}</option>)}
        </select>
        <select value={entitlement} onChange={(e) => setEntitlement(e.target.value)} className="px-3 py-2 rounded-xl border border-slate-200 bg-white">
          <option value="">All Entitlement Types</option>
          <option value="BOOLEAN">Boolean</option>
          <option value="NUMERIC_LIMIT">Numeric Quota</option>
          <option value="STRUCTURED_CONFIG">Structured Config</option>
        </select>
        <button type="button" onClick={() => onBatchToggle(filtered.map((f) => f.featureKey), true)} className="px-3 py-2 rounded-xl bg-slate-100 text-slate-700 font-semibold hover:bg-slate-200 cursor-pointer flex items-center gap-1">
          <CheckSquare className="w-3.5 h-3.5 text-emerald-600" /> Select All Eligible
        </button>
        <button type="button" onClick={() => onBatchToggle(filtered.map((f) => f.featureKey), false)} className="px-3 py-2 rounded-xl border border-slate-200 text-slate-600 font-semibold hover:bg-slate-50 cursor-pointer flex items-center gap-1">
          <Square className="w-3.5 h-3.5" /> Deselect Eligible
        </button>
      </div>

      <div className="space-y-4">
        {grouped.map(([cat, items]) => (
          <div key={cat} className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3">
            <div className="flex items-center justify-between border-b border-slate-100 pb-2">
              <h3 className="text-xs font-bold font-mono uppercase tracking-wider text-slate-700">{cat.replace(/_/g, ' ')}</h3>
              <span className="text-[11px] font-mono text-slate-400">{items.filter((i) => i.enabled).length}/{items.length} enabled</span>
            </div>
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-3">
              {items.map((f) => (
                <div key={f.featureKey} className={`p-3.5 rounded-xl border text-xs space-y-2 ${f.enabled ? 'bg-blue-50/30 border-blue-200' : 'bg-slate-50/60 border-slate-200/80'}`}>
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <span className="font-bold text-slate-900">{f.displayName}</span>
                      {f.isMandatory && <span className="ml-1.5 px-1.5 py-0.2 rounded text-[9px] font-bold bg-amber-100 text-amber-800">MANDATORY</span>}
                      <p className="text-[10px] font-mono text-slate-400">{f.featureKey} · {f.entitlementType}</p>
                    </div>
                    <input type="checkbox" checked={Boolean(f.enabled)} disabled={f.isMandatory} aria-label={`Enable ${f.displayName}`} onChange={(e) => onUpdateFeature(f.featureKey, { enabled: e.target.checked })} className="w-4 h-4 accent-blue-600 cursor-pointer mt-0.5" />
                  </div>
                  {f.enabled && f.entitlementType === 'NUMERIC_LIMIT' && (
                    <div className="flex flex-wrap items-center gap-2 pt-2 border-t border-slate-200/60">
                      <label className="flex items-center gap-1.5 text-[11px] text-slate-700">
                        <input type="checkbox" checked={Boolean(f.isUnlimited)} onChange={(e) => onUpdateFeature(f.featureKey, { isUnlimited: e.target.checked })} className="accent-blue-600" />
                        Unlimited
                      </label>
                      {!f.isUnlimited && (
                        <input type="number" min={0} value={f.numericLimit ?? 0} onChange={(e) => onUpdateFeature(f.featureKey, { numericLimit: Number(e.target.value) })} className="w-28 px-2.5 py-1 rounded-lg border border-slate-200 bg-white font-mono text-xs" />
                      )}
                    </div>
                  )}
                  {f.enabled && f.entitlementType === 'STRUCTURED_CONFIG' && (
                    <textarea rows={2} value={f.structuredConfigJson ?? f.defaultConfigJson ?? '{}'} onChange={(e) => onUpdateFeature(f.featureKey, { structuredConfigJson: e.target.value })} className="w-full p-2 rounded-lg border border-slate-200 bg-white font-mono text-[11px]" />
                  )}
                </div>
              ))}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
