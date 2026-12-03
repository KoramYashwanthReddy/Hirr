import React from 'react';
import { Calendar, Clock, XCircle, CheckCircle2 } from 'lucide-react';
import { FeatureScheduleItem } from '../../../types/system-admin-features.types';

interface Props {
  schedules: FeatureScheduleItem[];
  loading: boolean;
  status: string;
  onStatusChange: (v: string) => void;
  onCancel: (id: number) => Promise<boolean>;
}

export const FeatureSchedulesTable: React.FC<Props> = ({ schedules, loading, status, onStatusChange, onCancel }) => {
  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      <div className="p-5 border-b border-slate-100 flex items-center justify-between">
        <div>
          <h3 className="font-bold text-sm text-slate-800">Automated Release Triggers</h3>
          <p className="text-xs text-slate-500 mt-0.5">Scheduled progressive rollouts and off-peak flag cutovers</p>
        </div>
        <select
          value={status}
          onChange={(e) => onStatusChange(e.target.value)}
          className="py-1.5 px-2.5 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700 focus:outline-none"
        >
          <option value="ALL">All Statuses</option>
          <option value="PENDING">Pending</option>
          <option value="COMPLETED">Completed</option>
          <option value="FAILED">Failed</option>
          <option value="CANCELLED">Cancelled</option>
        </select>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading release schedule...</span>
        </div>
      ) : schedules.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <Calendar className="w-10 h-10 text-slate-300 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No scheduled release actions queued.</p>
          <p className="text-slate-400 mt-1">Schedule date-based flag triggers to automate deployments.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-4">Schedule Name</th>
                <th className="py-3 px-4">Feature Flag</th>
                <th className="py-3 px-4">Operation</th>
                <th className="py-3 px-4">Execution Time</th>
                <th className="py-3 px-4">Status</th>
                <th className="py-3 px-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {schedules.map((s) => (
                <tr key={s.id} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-3.5 px-4">
                    <div className="font-bold text-slate-900">{s.name}</div>
                    {s.description && <div className="text-[11px] text-slate-400 mt-0.5">{s.description}</div>}
                  </td>
                  <td className="py-3.5 px-4 font-mono font-bold text-blue-600">{s.featureFlagKey}</td>
                  <td className="py-3.5 px-4">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">
                      {s.operationType}
                    </span>
                  </td>
                  <td className="py-3.5 px-4">
                    <div className="flex items-center gap-1.5 text-slate-700">
                      <Clock className="w-3.5 h-3.5 text-slate-400" />
                      <span>{s.scheduledTimeFormatted || s.scheduledTime}</span>
                    </div>
                  </td>
                  <td className="py-3.5 px-4">
                    <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${
                      s.status === 'COMPLETED'
                        ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                        : s.status === 'PENDING'
                        ? 'bg-blue-50 text-blue-700 border-blue-200'
                        : 'bg-rose-50 text-rose-700 border-rose-200'
                    }`}>
                      {s.status}
                    </span>
                  </td>
                  <td className="py-3.5 px-4 text-right">
                    {s.status === 'PENDING' && (
                      <button
                        type="button"
                        onClick={() => onCancel(s.id)}
                        className="px-2.5 py-1 text-xs font-semibold rounded-lg border border-slate-200 text-slate-600 hover:bg-slate-50"
                      >
                        Cancel
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
