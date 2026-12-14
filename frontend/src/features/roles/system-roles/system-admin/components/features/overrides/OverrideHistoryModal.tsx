import React, { useEffect, useState } from 'react';
import { X, History } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { CompanyOverrideItem } from '../../../types/system-admin-features.types';
import type { CompanyOverrideHistoryItem } from '../../../types/system-admin-features-extra.types';

interface Props {
  overrideItem: CompanyOverrideItem | null;
  onClose: () => void;
}

export const OverrideHistoryModal: React.FC<Props> = ({ overrideItem, onClose }) => {
  const [items, setItems] = useState<CompanyOverrideHistoryItem[]>([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!overrideItem) return;
    setLoading(true);
    systemAdminFeaturesApi.getCompanyOverrideHistory(overrideItem.id)
      .then(setItems)
      .catch(() => setItems([]))
      .finally(() => setLoading(false));
  }, [overrideItem]);

  if (!overrideItem) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-lg bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden flex flex-col max-h-[80vh]">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <History className="w-4 h-4 text-blue-600" />
            <div>
              <h2 className="text-sm font-bold text-slate-900">Override Audit History</h2>
              <p className="text-[11px] text-slate-500">{overrideItem.companyName} • {overrideItem.featureFlagKey}</p>
            </div>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <div className="p-6 overflow-y-auto text-xs space-y-2.5">
          {loading ? (
            <p className="text-center text-slate-400 py-6">Loading override history...</p>
          ) : items.length === 0 ? (
            <p className="text-center text-slate-400 py-6">No history entries recorded.</p>
          ) : (
            items.map((item) => (
              <div key={item.id} className="p-3 rounded-xl bg-slate-50 border border-slate-200/80">
                <div className="flex justify-between font-bold text-slate-900">
                  <span>{item.action}</span>
                  <span className="font-mono text-[10px] text-slate-400">{new Date(item.timestamp).toLocaleString()}</span>
                </div>
                <p className="text-slate-600 mt-1">{item.details || 'Override state updated'}</p>
                <p className="text-[10px] text-slate-400 mt-1">Actor: {item.actorEmail || 'System'}</p>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
};
