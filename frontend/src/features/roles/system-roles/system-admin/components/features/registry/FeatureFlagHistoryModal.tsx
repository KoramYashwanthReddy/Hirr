import React, { useEffect, useState } from 'react';
import { X, History } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { FeatureFlagItem } from '../../../types/system-admin-features.types';
import type { FeatureFlagHistoryItem } from '../../../types/system-admin-features-extra.types';

interface Props {
  flag: FeatureFlagItem | null;
  onClose: () => void;
}

export const FeatureFlagHistoryModal: React.FC<Props> = ({ flag, onClose }) => {
  const [items, setItems] = useState<FeatureFlagHistoryItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!flag) return;
    setLoading(true);
    setError(null);
    systemAdminFeaturesApi
      .getFeatureHistory(flag.id)
      .then(setItems)
      .catch((err: unknown) => setError(err instanceof Error ? err.message : 'Failed to load flag history.'))
      .finally(() => setLoading(false));
  }, [flag]);

  if (!flag) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-xl bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden flex flex-col max-h-[85vh]">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <History className="w-4 h-4 text-blue-600" />
            <div>
              <h2 className="text-sm font-bold text-slate-900">Configuration History</h2>
              <p className="font-mono text-[11px] text-slate-500">{flag.flagKey}</p>
            </div>
          </div>
          <button type="button" onClick={onClose} aria-label="Close history" className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-6 overflow-y-auto flex-1 text-xs">
          {loading ? (
            <p className="text-center text-slate-400 py-8">Loading configuration history...</p>
          ) : error ? (
            <p role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-rose-700">{error}</p>
          ) : items.length === 0 ? (
            <p className="text-center text-slate-400 py-8">No historical changes recorded yet.</p>
          ) : (
            <ol className="space-y-3 border-l-2 border-slate-200 pl-4">
              {items.map((item) => (
                <li key={item.id} className="relative bg-slate-50 rounded-xl p-3 border border-slate-200/80">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold text-slate-900">{item.action}</span>
                    <span className="font-mono text-[10px] text-slate-400">{new Date(item.timestamp).toLocaleString()}</span>
                  </div>
                  <p className="text-slate-600 mt-1">{item.details || 'Configuration updated'}</p>
                  <div className="text-[10px] text-slate-400 mt-1">Actor: {item.actorEmail || 'System'}</div>
                </li>
              ))}
            </ol>
          )}
        </div>
      </div>
    </div>
  );
};
