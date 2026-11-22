import React from 'react';
import { Mail, RefreshCw, AlertCircle, CheckCircle2 } from 'lucide-react';
import { BillingNotificationItem } from '../../types/system-admin-billing.types';

interface Props {
  notifications: BillingNotificationItem[];
  onRetry: (id: number) => void;
  retryingId: number | null;
}

export const BillingNotificationsTable: React.FC<Props> = ({ notifications, onRetry, retryingId }) => {
  if (notifications.length === 0) {
    return (
      <div className="p-12 text-center bg-white rounded-2xl border border-slate-200/80">
        <Mail className="w-10 h-10 text-slate-300 mx-auto mb-2" />
        <h3 className="text-sm font-bold text-slate-800">No Billing Notifications Dispatched</h3>
        <p className="text-xs text-slate-500 mt-1">No transactional billing or subscription emails recorded yet.</p>
      </div>
    );
  }

  return (
    <div className="overflow-hidden bg-white rounded-2xl border border-slate-200/80 shadow-xs">
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-slate-200/70 bg-slate-50/70 text-[10px] font-mono uppercase tracking-wider text-slate-400 font-bold">
              <th className="py-3 px-4">Recipient</th>
              <th className="py-3 px-4">Subject</th>
              <th className="py-3 px-4">Template</th>
              <th className="py-3 px-4">Status</th>
              <th className="py-3 px-4">Dispatched</th>
              <th className="py-3 px-4 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 text-xs">
            {notifications.map((n) => (
              <tr key={n.id} className="hover:bg-blue-50/30 transition-colors">
                <td className="py-3 px-4 font-mono font-medium text-slate-900">{n.recipientEmail}</td>
                <td className="py-3 px-4 font-semibold text-slate-800">{n.subject}</td>
                <td className="py-3 px-4">
                  <span className="px-2 py-0.5 rounded-md font-mono text-[10px] font-bold bg-slate-100 text-slate-700">
                    {n.templateType}
                  </span>
                </td>
                <td className="py-3 px-4">
                  <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border inline-flex items-center gap-1 ${
                    n.status === 'DELIVERED'
                      ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                      : n.status === 'FAILED'
                      ? 'bg-rose-50 text-rose-700 border-rose-200'
                      : 'bg-amber-50 text-amber-700 border-amber-200'
                  }`}>
                    {n.status === 'DELIVERED' ? <CheckCircle2 className="w-3 h-3" /> : <AlertCircle className="w-3 h-3" />}
                    {n.status}
                  </span>
                </td>
                <td className="py-3 px-4 text-slate-500 text-[11px]">
                  {n.sentAt ? new Date(n.sentAt).toLocaleString() : 'Pending'}
                </td>
                <td className="py-3 px-4 text-right">
                  {n.status === 'FAILED' && (
                    <button
                      type="button"
                      disabled={retryingId === n.id}
                      onClick={() => onRetry(n.id)}
                      className="px-2.5 py-1 rounded-lg text-xs font-semibold bg-rose-50 text-rose-700 hover:bg-rose-100 border border-rose-200 cursor-pointer inline-flex items-center gap-1 disabled:opacity-50"
                    >
                      <RefreshCw className={`w-3 h-3 ${retryingId === n.id ? 'animate-spin' : ''}`} />
                      Retry
                    </button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
