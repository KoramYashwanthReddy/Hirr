import React, { useEffect, useState, useCallback } from 'react';
import { X, Search, Power } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { EnvironmentItem } from '../../../types/system-admin-features.types';
import type { FeatureEnvironmentConfigItem } from '../../../types/system-admin-features-extra.types';

interface Props {
  environment: EnvironmentItem | null;
  onClose: () => void;
  onUpdated: () => void;
}

export const EnvironmentFeatureMatrixModal: React.FC<Props> = ({ environment, onClose, onUpdated }) => {
  const [items, setItems] = useState<FeatureEnvironmentConfigItem[]>([]);
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(false);
  const [togglingId, setTogglingId] = useState<number | null>(null);

  const load = useCallback(async () => {
    if (!environment) return;
    setLoading(true);
    try {
      const res = await systemAdminFeaturesApi.getEnvironmentFeatures(environment.id, search);
      setItems(res.content);
    } catch {
      setItems([]);
    } finally {
      setLoading(false);
    }
  }, [environment, search]);

  useEffect(() => { load(); }, [load]);

  if (!environment) return null;

  const handleToggle = async (item: FeatureEnvironmentConfigItem) => {
    const next = !item.enabled;
    if (environment.key.toLowerCase().includes('prod')) {
      const ok = window.confirm(`${next ? 'Enable' : 'Disable'} "${item.flagKey}" in ${environment.name}?`);
      if (!ok) return;
    }
    setTogglingId(item.featureFlagId);
    try {
      await systemAdminFeaturesApi.toggleEnvironmentFeature(environment.id, item.featureFlagId, next);
      await load();
      onUpdated();
    } finally {
      setTogglingId(null);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-2xl bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden flex flex-col max-h-[85vh]">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div>
            <h2 className="text-sm font-bold text-slate-900">Configure Environment Flags — {environment.name}</h2>
            <p className="font-mono text-[11px] text-slate-500">{environment.key}</p>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <div className="p-4 border-b border-slate-100">
          <div className="relative">
            <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Filter flags in this environment..." className="w-full pl-9 pr-3 py-2 text-xs rounded-xl border border-slate-200 bg-slate-50" />
          </div>
        </div>
        <div className="p-5 overflow-y-auto flex-1 divide-y divide-slate-100 text-xs">
          {loading ? (
            <p className="text-center text-slate-400 py-8">Loading environment feature matrix...</p>
          ) : items.length === 0 ? (
            <p className="text-center text-slate-400 py-8">No feature configurations found for this environment.</p>
          ) : (
            items.map((item) => (
              <div key={item.featureFlagId} className="py-3 flex items-center justify-between gap-4">
                <div>
                  <div className="font-mono font-bold text-slate-900">{item.flagKey}</div>
                  <div className="text-slate-600">{item.featureName}</div>
                </div>
                <button
                  type="button"
                  disabled={togglingId === item.featureFlagId}
                  onClick={() => handleToggle(item)}
                  className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-bold border cursor-pointer ${item.enabled ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-slate-100 text-slate-600 border-slate-200'}`}
                >
                  <Power className="w-3.5 h-3.5" /> {item.enabled ? 'Enabled' : 'Disabled'}
                </button>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
};
