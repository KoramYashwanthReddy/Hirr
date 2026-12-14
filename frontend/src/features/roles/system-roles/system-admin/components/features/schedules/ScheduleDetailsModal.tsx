import React, { useEffect, useState } from 'react';
import { X, Clock, RotateCw, Ban } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { FeatureScheduleItem } from '../../../types/system-admin-features.types';
import type { FeatureScheduleHistoryItem } from '../../../types/system-admin-features-extra.types';

interface Props {
  schedule: FeatureScheduleItem | null;
  onClose: () => void;
  onRetry: (id: number) => Promise<boolean>;
  onCancel: (id: number) => Promise<boolean>;
}

export const ScheduleDetailsModal: React.FC<Props> = ({ schedule, onClose, onRetry, onCancel }) => {
  const [history, setHistory] = useState<FeatureScheduleHistoryItem[]>([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!schedule) return;
    setLoading(true);
    systemAdminFeaturesApi.getScheduleHistory(schedule.id)
      .then(setHistory)
      .catch(() => setHistory([]))
      .finally(() => setLoading(false));
  }, [schedule]);

  if (!schedule) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-lg bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden flex flex-col max-h-[85vh]">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Clock className="w-4 h-4 text-blue-600" />
            <div>
              <h2 className="text-sm font-bold text-slate-900">{schedule.name}</h2>
              <p className="font-mono text-[11px] text-slate-500">{schedule.featureFlagKey} • {schedule.operationType}</p>
            </div>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>

        <div className="p-6 overflow-y-auto flex-1 space-y-4 text-xs">
          <div className="grid grid-cols-2 gap-3 p-3.5 rounded-xl bg-slate-50 border border-slate-200">
            <div><span className="text-slate-400 block text-[10px] uppercase font-bold">Status</span><strong>{schedule.status}</strong></div>
            <div><span className="text-slate-400 block text-[10px] uppercase font-bold">Attempts</span><strong>{schedule.attemptCount} / {schedule.maxRetries}</strong></div>
            <div><span className="text-slate-400 block text-[10px] uppercase font-bold">Scheduled Time</span><span>{schedule.scheduledTimeFormatted || new Date(schedule.scheduledTime).toLocaleString()}</span></div>
            <div><span className="text-slate-400 block text-[10px] uppercase font-bold">Environment</span><span>{schedule.environmentKey || 'Global'}</span></div>
          </div>

          {schedule.failureReason && (
            <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700">
              <strong>Last Failure:</strong> {schedule.failureReason} {schedule.lastErrorCode ? `(${schedule.lastErrorCode})` : ''}
            </div>
          )}

          <div>
            <h3 className="font-bold text-slate-700 mb-2">Execution History</h3>
            {loading ? (
              <p className="text-slate-400">Loading execution history...</p>
            ) : history.length === 0 ? (
              <p className="text-slate-400">No execution attempts recorded yet.</p>
            ) : (
              <div className="space-y-2">
                {history.map((h) => (
                  <div key={h.id} className="p-3 rounded-xl border border-slate-200 bg-white">
                    <div className="flex justify-between font-semibold text-slate-900">
                      <span>{h.action}</span>
                      <span className="font-mono text-[10px] text-slate-400">{new Date(h.timestamp).toLocaleString()}</span>
                    </div>
                    {h.details && <p className="text-slate-600 mt-1">{h.details}</p>}
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>

        <div className="px-6 py-3.5 border-t border-slate-100 bg-slate-50 flex justify-end gap-2 text-xs">
          {schedule.status === 'FAILED' && (
            <button type="button" onClick={async () => { await onRetry(schedule.id); onClose(); }} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 cursor-pointer">
              <RotateCw className="w-3.5 h-3.5" /> Retry Execution
            </button>
          )}
          {(schedule.status === 'SCHEDULED' || schedule.status === 'DRAFT' || schedule.status === 'PENDING') && (
            <button type="button" onClick={async () => { await onCancel(schedule.id); onClose(); }} className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-rose-50 text-rose-700 border border-rose-200 font-semibold hover:bg-rose-100 cursor-pointer">
              <Ban className="w-3.5 h-3.5" /> Cancel Schedule
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
