import React from 'react';
import { Mail, Smartphone, Globe, Radio, CheckCircle2, Clock, AlertTriangle } from 'lucide-react';
import { NotificationDeliveryItem, NotificationChannel, NotificationDeliveryStatus } from '../../types/system-admin-notifications.types';

export interface NotificationsDeliveriesTabProps {
  deliveries: NotificationDeliveryItem[];
}

export const NotificationsDeliveriesTab: React.FC<NotificationsDeliveriesTabProps> = ({
  deliveries,
}) => {
  const getChannelBadge = (ch: NotificationChannel) => {
    switch (ch) {
      case 'EMAIL':
        return { label: 'Email SMTP', icon: Mail, bg: 'bg-blue-50 text-blue-700 border-blue-200' };
      case 'SMS':
        return { label: 'SMS Gateway', icon: Smartphone, bg: 'bg-indigo-50 text-indigo-700 border-indigo-200' };
      case 'WEBHOOK':
        return { label: 'Webhook Relay', icon: Globe, bg: 'bg-emerald-50 text-emerald-700 border-emerald-200' };
      default:
        return { label: 'In-App SSE', icon: Radio, bg: 'bg-slate-100 text-slate-700 border-slate-200' };
    }
  };

  const getStatusBadge = (st: NotificationDeliveryStatus) => {
    switch (st) {
      case 'DELIVERED':
        return { icon: CheckCircle2, bg: 'bg-emerald-50 text-emerald-700 border-emerald-200' };
      case 'PENDING':
        return { icon: Clock, bg: 'bg-blue-50 text-blue-700 border-blue-200' };
      case 'RETRYING':
        return { icon: AlertTriangle, bg: 'bg-amber-50 text-amber-700 border-amber-200' };
      default:
        return { icon: AlertTriangle, bg: 'bg-rose-50 text-rose-700 border-rose-200' };
    }
  };

  return (
    <div className="rounded-3xl border border-slate-200/90 bg-white overflow-hidden shadow-xs">
      <div className="p-6 border-b border-slate-100 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold font-display text-slate-900">
            Outbound Delivery Audit Ledger
          </h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Cryptographically logged notification transmissions across SMTP, SMS, Webhooks, and SSE channels.
          </p>
        </div>
        <span className="text-xs font-mono text-slate-400">
          Total Logged: {deliveries.length}
        </span>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse text-xs">
          <thead>
            <tr className="bg-slate-50/80 border-b border-slate-200/80 text-[11px] font-semibold text-slate-500 uppercase tracking-wider">
              <th className="py-3 px-4">Recipient</th>
              <th className="py-3 px-4">Channel</th>
              <th className="py-3 px-4">Subject / Event</th>
              <th className="py-3 px-4">Status</th>
              <th className="py-3 px-4">Latency</th>
              <th className="py-3 px-4">Retries</th>
              <th className="py-3 px-4 text-right">Dispatched At</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {deliveries.length === 0 ? (
              <tr>
                <td colSpan={6} className="py-12 text-center text-xs text-slate-400 font-medium">
                  No delivery audit logs recorded yet. Outgoing dispatches will appear here.
                </td>
              </tr>
            ) : (
              deliveries.map((d) => {
                const ch = getChannelBadge(d.channel);
                const ChIcon = ch.icon;
                const st = getStatusBadge(d.status);
                const StIcon = st.icon;
                return (
                  <tr key={d.id} className="hover:bg-slate-50/60 transition-colors">
                    <td className="py-3 px-4 font-mono font-medium text-slate-900 max-w-[200px] truncate">
                      {d.recipient}
                    </td>
                    <td className="py-3 px-4">
                      <span className={`inline-flex items-center gap-1.5 px-2 py-0.5 rounded text-[10px] font-mono font-semibold border ${ch.bg}`}>
                        <ChIcon className="w-3 h-3" />
                        {ch.label}
                      </span>
                    </td>
                    <td className="py-3 px-4 font-medium text-slate-800 max-w-xs truncate">
                      {d.subject}
                      {d.errorReason && (
                        <span className="block text-[10px] text-rose-600 font-mono mt-0.5 truncate">
                          {d.errorReason}
                        </span>
                      )}
                    </td>
                    <td className="py-3 px-4">
                      <span className={`inline-flex items-center gap-1 px-2 py-0.5 rounded text-[10px] font-mono font-bold border ${st.bg}`}>
                        <StIcon className="w-3 h-3" />
                        {d.status}
                      </span>
                    </td>
                    <td className="py-3 px-4 font-mono text-slate-600">
                      {d.latencyMs}ms
                    </td>
                    <td className="py-3 px-4 font-mono text-slate-600">
                      {d.retryCount}
                    </td>
                    <td className="py-3 px-4 text-right font-mono text-slate-400">
                      {d.dispatchedAt}
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};
