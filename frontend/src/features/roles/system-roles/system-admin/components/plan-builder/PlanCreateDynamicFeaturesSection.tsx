import React, { useMemo, useState } from 'react';
import { ChevronDown, ChevronRight, Plus, Search, Sparkles, X } from 'lucide-react';
import { PlanFeatureConfigItem } from '../../types/system-admin-plan-builder.types';

export interface PlanCreateDynamicFeaturesSectionProps {
  features: PlanFeatureConfigItem[];
  loading: boolean;
  showAll: boolean;
  onToggleShowAll: () => void;
  onUpdateFeature: (key: string, patch: Partial<PlanFeatureConfigItem>) => void;
  onBatchSet: (keys: string[], enabled: boolean) => void;
  highlights: string[];
  onChangeHighlights: (next: string[]) => void;
  onAutoFillHighlights: () => void;
}

export const PlanCreateDynamicFeaturesSection: React.FC<PlanCreateDynamicFeaturesSectionProps> = ({
  features,
  loading,
  showAll,
  onToggleShowAll,
  onUpdateFeature,
  onBatchSet,
  highlights,
  onChangeHighlights,
  onAutoFillHighlights,
}) => {
  const [search, setSearch] = useState('');
  const [activeCat, setActiveCat] = useState('ALL');
  const [expanded, setExpanded] = useState<Record<string, boolean>>({});
  const [newBullet, setNewBullet] = useState('');

  const categories = useMemo(() => Array.from(new Set(features.map((f) => f.category))).sort(), [features]);
  const selectedCount = useMemo(() => features.filter((f) => f.enabled).length, [features]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return features.filter((f) => {
      if (activeCat !== 'ALL' && f.category !== activeCat) return false;
      return !q || f.displayName.toLowerCase().includes(q) || f.featureKey.toLowerCase().includes(q);
    });
  }, [features, activeCat, search]);

  const grouped = useMemo(() => {
    const map = new Map<string, PlanFeatureConfigItem[]>();
    filtered.forEach((f) => {
      const list = map.get(f.category) || [];
      list.push(f);
      map.set(f.category, list);
    });
    return Array.from(map.entries());
  }, [filtered]);

  const setAllExpanded = (val: boolean) => {
    const next: Record<string, boolean> = {};
    categories.forEach((c) => { next[c] = val; });
    setExpanded(next);
  };

  return (
    <div className="space-y-4">
      <div className="p-4 rounded-2xl border border-slate-200 bg-white space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h4 className="text-sm font-bold text-slate-900">Dynamic Platform Features</h4>
            <p className="text-[11px] text-slate-500">Select the granular features and entitlements enabled for this plan.</p>
          </div>
          <div className="flex items-center gap-2">
            <button type="button" onClick={onToggleShowAll} className="px-2.5 py-1 rounded-lg border border-slate-200 text-[11px] font-semibold text-slate-600 hover:border-blue-400 cursor-pointer">
              {showAll ? 'Audience Only' : 'Show All Catalog'}
            </button>
            <span className="px-2.5 py-1 rounded-full text-[11px] font-bold bg-blue-50 text-blue-700 border border-blue-200 font-mono">
              {selectedCount} / {features.length} Selected
            </span>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="relative flex-1 min-w-44">
            <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input type="text" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search features by name or key..." className="w-full pl-8 pr-3 py-1.5 rounded-lg border border-slate-200 text-xs hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600" />
          </div>
          <button type="button" onClick={() => setAllExpanded(true)} className="px-2.5 py-1.5 rounded-lg border border-slate-200 text-[11px] font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer">Expand All</button>
          <button type="button" onClick={() => setAllExpanded(false)} className="px-2.5 py-1.5 rounded-lg border border-slate-200 text-[11px] font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer">Collapse All</button>
          <button type="button" onClick={() => onBatchSet(filtered.map((f) => f.featureKey), true)} className="px-2.5 py-1.5 rounded-lg border border-slate-200 text-[11px] font-semibold text-blue-700 hover:bg-blue-50 cursor-pointer">Select All</button>
          <button type="button" onClick={() => onBatchSet(filtered.map((f) => f.featureKey), false)} className="px-2.5 py-1.5 rounded-lg border border-slate-200 text-[11px] font-semibold text-slate-600 hover:bg-slate-50 cursor-pointer">Reset Mandatory</button>
        </div>

        <div className="flex flex-wrap gap-1.5">
          <button type="button" onClick={() => setActiveCat('ALL')} className={`px-3 py-1 rounded-full text-[11px] font-semibold cursor-pointer transition-colors ${activeCat === 'ALL' ? 'bg-blue-600 text-white' : 'bg-slate-100 text-slate-600 hover:bg-slate-200'}`}>
            All Categories
          </button>
          {categories.map((cat) => (
            <button key={cat} type="button" onClick={() => setActiveCat(cat)} className={`px-3 py-1 rounded-full text-[11px] font-semibold cursor-pointer transition-colors ${activeCat === cat ? 'bg-blue-600 text-white' : 'bg-slate-100 text-slate-600 hover:bg-slate-200'}`}>
              {cat.replace(/_/g, ' ')}
            </button>
          ))}
        </div>

        {loading ? (
          <p className="text-center text-slate-400 py-6 text-xs">Loading catalog features…</p>
        ) : grouped.length === 0 ? (
          <p className="text-center text-slate-400 py-6 text-xs">No catalog features found for this filter.</p>
        ) : (
          <div className="space-y-2">
            {grouped.map(([cat, items]) => {
              const isOpen = expanded[cat] ?? true;
              const enabledInGroup = items.filter((i) => i.enabled).length;
              const allEnabled = enabledInGroup === items.length;
              return (
                <div key={cat} className="rounded-xl border border-slate-200 overflow-hidden">
                  <div className="px-3.5 py-2.5 bg-slate-50/70 flex items-center justify-between gap-2">
                    <button type="button" onClick={() => setExpanded((p) => ({ ...p, [cat]: !isOpen }))} className="flex items-center gap-2 text-left cursor-pointer flex-1">
                      {isOpen ? <ChevronDown className="w-4 h-4 text-slate-500" /> : <ChevronRight className="w-4 h-4 text-slate-500" />}
                      <span className="text-xs font-bold text-slate-900">{cat.replace(/_/g, ' ')}</span>
                      <span className="px-2 py-0.5 rounded-full text-[10px] font-mono bg-blue-50 text-blue-700 font-semibold">{enabledInGroup}/{items.length} Enabled</span>
                    </button>
                    <button type="button" onClick={() => onBatchSet(items.map((i) => i.featureKey), !allEnabled)} className="px-2.5 py-1 rounded-lg border border-slate-200 bg-white text-[11px] font-semibold text-slate-700 hover:bg-slate-100 cursor-pointer">
                      {allEnabled ? 'Disable Group' : 'Enable Group'}
                    </button>
                  </div>
                  {isOpen && (
                    <div className="divide-y divide-slate-100 bg-white">
                      {items.map((f) => (
                        <div key={f.featureKey} className="px-3.5 py-2.5 flex flex-wrap items-center justify-between gap-2 hover:bg-slate-50/60">
                          <div className="min-w-0 flex-1">
                            <p className="text-xs font-semibold text-slate-900">{f.displayName} {f.isMandatory && <span className="ml-1 px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 text-[9px]">MANDATORY</span>}</p>
                            <p className="text-[10px] font-mono text-slate-400">{f.featureKey}</p>
                          </div>
                          <div className="flex items-center gap-2">
                            {f.enabled && f.entitlementType === 'NUMERIC_LIMIT' && (
                              <div className="flex items-center gap-1.5">
                                <label className="text-[11px] text-slate-600 flex items-center gap-1 cursor-pointer">
                                  <input type="checkbox" checked={f.isUnlimited} onChange={(e) => onUpdateFeature(f.featureKey, { isUnlimited: e.target.checked })} className="accent-blue-600" />
                                  ∞
                                </label>
                                {!f.isUnlimited && (
                                  <input type="number" min={0} value={f.numericLimit ?? 0} onChange={(e) => onUpdateFeature(f.featureKey, { numericLimit: Number(e.target.value) })} className="w-20 px-2 py-1 rounded border border-slate-200 font-mono text-xs" />
                                )}
                              </div>
                            )}
                            <input type="checkbox" checked={f.enabled} disabled={f.isMandatory} onChange={(e) => onUpdateFeature(f.featureKey, { enabled: e.target.checked })} className="w-4 h-4 accent-blue-600 cursor-pointer" />
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>

      <div className="p-4 rounded-2xl border border-slate-200 bg-white space-y-3">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h4 className="text-sm font-bold text-slate-900">Plan Card Highlights</h4>
            <p className="text-[11px] text-slate-500">Key bullet points visible to users on the pricing card.</p>
          </div>
          <button type="button" onClick={onAutoFillHighlights} className="px-3 py-1.5 rounded-xl border border-blue-200 bg-blue-50 text-blue-700 text-xs font-semibold hover:bg-blue-100 cursor-pointer flex items-center gap-1.5">
            <Sparkles className="w-3.5 h-3.5" /> Auto-fill from Selected
          </button>
        </div>

        <div className="space-y-2">
          {highlights.map((item, idx) => (
            <div key={idx} className="flex items-center gap-2">
              <input
                type="text"
                value={item}
                onChange={(e) => onChangeHighlights(highlights.map((h, i) => (i === idx ? e.target.value : h)))}
                className="flex-1 rounded-xl border border-slate-200 px-3 py-2 text-xs focus:outline-none focus:ring-2 focus:ring-blue-600"
              />
              <button type="button" onClick={() => onChangeHighlights(highlights.filter((_, i) => i !== idx))} aria-label="Remove highlight" className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 cursor-pointer">
                <X className="w-4 h-4" />
              </button>
            </div>
          ))}
          <div className="flex items-center gap-2">
            <input
              type="text"
              value={newBullet}
              onChange={(e) => setNewBullet(e.target.value)}
              placeholder="Add custom highlight bullet..."
              className="flex-1 rounded-xl border border-slate-200 px-3 py-2 text-xs focus:outline-none focus:ring-2 focus:ring-blue-600"
            />
            <button
              type="button"
              onClick={() => {
                if (!newBullet.trim()) return;
                onChangeHighlights([...highlights, newBullet.trim()]);
                setNewBullet('');
              }}
              className="px-3 py-2 rounded-xl border border-blue-200 bg-blue-50/50 text-blue-700 text-xs font-semibold hover:bg-blue-100 cursor-pointer flex items-center gap-1"
            >
              <Plus className="w-3.5 h-3.5" /> Add Highlight Bullet
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
