import React from 'react';
import { Layers, Eye, Calendar, XCircle, Pause, Play, ArrowRightLeft } from 'lucide-react';
import { SubscriptionItem } from '../../types/system-admin-billing.types';

interface Props {
  subscriptions: SubscriptionItem[];
  onSelect: (sub: SubscriptionItem) => void;
  onExtendGrace: (sub: SubscriptionItem) => void;
  onCancel: (sub: SubscriptionItem) => void;
  onPause: (sub: SubscriptionItem) => void;
  onResume: (sub: SubscriptionItem) => void;
}

export const SubscriptionsTable: React.FC<Props> = ({
  subscriptions,
  onSelect,
  onExtendGrace,
  onCancel,
  onPause,
  onResume,
}) => {
  const getBadge = (status: string) => {
    switch (status) {
      case 'ACTIVE':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
            ACTIVE
          </span>
        );
      case 'IN_GRACE_PERIOD':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-amber-50 text-amber-700 border border-amber-200">
            IN GRACE
          </span>
        );
      case 'CANCEL_SCHEDULED':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-indigo-50 text-indigo-700 border border-indigo-200">
            CANCEL SCHEDULED
          </span>
        );
      case 'PAST_DUE':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-rose-50 text-rose-700 border border-rose-200">
            PAST DUE
          </span>
        );
      case 'TRIALING':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700 border border-blue-200">
            TRIALING
          </span>
        );
      case 'PAUSED':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">
            PAUSED
          </span>
        );
      default:
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">
            {status}
          </span>
        );
    }
  };

  if (subscriptions.length === 0) {
    return (
      <div className="p-12 text-center bg-white rounded-2xl border border-slate-200/80">
        <Layers className="w-10 h-10 text-slate-300 mx-auto mb-2" />
        <h3 className="text-sm font-bold text-slate-800">No Subscriptions Found</h3>
        <p className="text-xs text-slate-500 mt-1">No tenant subscriptions match current filters.</p>
      </div>
    );
  }

  return (
    <div className="overflow-hidden bg-white rounded-2xl border border-slate-200/80 shadow-xs">
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-slate-200/70 bg-slate-50/70 text-[10px] font-mono uppercase tracking-wider text-slate-400 font-bold">
              <th className="py-3 px-4">Sub ID</th>
              <th className="py-3 px-4">Subscriber / Tenant</th>
              <th className="py-3 px-4">Plan & Tier</th>
              <th className="py-3 px-4">Amount / Cadence</th>
              <th className="py-3 px-4">Status</th>
              <th className="py-3 px-4">Period End / Grace</th>
              <th className="py-3 px-4 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 text-xs">
            {subscriptions.map((sub) => (
              <tr
                key={sub.subscriptionId}
                onClick={() => onSelect(sub)}
                className="hover:bg-blue-50/40 transition-colors cursor-pointer group"
              >
                <td className="py-3 px-4 font-mono font-bold text-blue-600 group-hover:underline">
                  #{sub.subscriptionId}
                </td>
                <td className="py-3 px-4">
                  <p className="font-semibold text-slate-800">
                    {sub.companyName || sub.userName || `Customer #${sub.companyId || sub.userId}`}
                  </p>
                  <p className="text-[11px] text-slate-400">{sub.userEmail}</p>
                </td>
                <td className="py-3 px-4">
                  <span className="font-bold text-slate-900">{sub.planName || sub.planCode}</span>
                  <p className="text-[10px] text-slate-400 font-mono">{sub.subscriberType}</p>
                </td>
                <td className="py-3 px-4 font-bold text-slate-900 font-display">
                  {sub.currency === 'INR' ? '₹' : '$'}
                  {(sub.amount ?? 0).toLocaleString()}
                  <span className="text-[10px] text-slate-400 font-normal ml-1">/ {sub.billingInterval}</span>
                </td>
                <td className="py-3 px-4">{getBadge(sub.status)}</td>
                <td className="py-3 px-4 text-slate-500 font-mono text-[11px]">
                  {sub.status === 'IN_GRACE_PERIOD' && sub.gracePeriodExpiresAt ? (
                    <span className="text-amber-600 font-bold">
                      Expires: {new Date(sub.gracePeriodExpiresAt).toLocaleDateString()}
                    </span>
                  ) : sub.currentPeriodEnd ? (
                    new Date(sub.currentPeriodEnd).toLocaleDateString()
                  ) : (
                    'Ongoing'
                  )}
                </td>
                <td className="py-3 px-4 text-right" onClick={(e) => e.stopPropagation()}>
                  <div className="flex items-center justify-end gap-1.5">
                    <button
                      type="button"
                      onClick={() => onSelect(sub)}
                      title="Inspect Subscription"
                      className="p-1 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100"
                    >
                      <Eye className="w-4 h-4" />
                    </button>
                    {sub.status === 'IN_GRACE_PERIOD' && (
                      <button
                        type="button"
                        onClick={() => onExtendGrace(sub)}
                        title="Extend Grace Period"
                        className="px-2 py-1 rounded-lg text-[11px] font-semibold bg-amber-50 text-amber-700 border border-amber-200 hover:bg-amber-100 cursor-pointer"
                      >
                        Extend
                      </button>
                    )}
                    {sub.status === 'ACTIVE' && (
                      <button
                        type="button"
                        onClick={() => onPause(sub)}
                        title="Pause Subscription"
                        className="p-1 rounded-lg text-slate-500 hover:text-slate-800 hover:bg-slate-100 cursor-pointer"
                      >
                        <Pause className="w-3.5 h-3.5" />
                      </button>
                    )}
                    {sub.status === 'PAUSED' && (
                      <button
                        type="button"
                        onClick={() => onResume(sub)}
                        title="Resume Subscription"
                        className="p-1 rounded-lg text-emerald-600 hover:text-emerald-800 hover:bg-emerald-50 cursor-pointer"
                      >
                        <Play className="w-3.5 h-3.5" />
                      </button>
                    )}
                    {sub.status !== 'CANCELLED' && (
                      <button
                        type="button"
                        onClick={() => onCancel(sub)}
                        title="Cancel Subscription"
                        className="p-1 rounded-lg text-rose-500 hover:text-rose-800 hover:bg-rose-50 cursor-pointer"
                      >
                        <XCircle className="w-3.5 h-3.5" />
                      </button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
