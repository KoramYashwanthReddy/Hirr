import React, { useState } from 'react';
import { Building2, Calendar, AlertCircle, MoreVertical, ShieldAlert } from 'lucide-react';
import { SubscriptionItem } from '../../types/system-admin-billing.types';

interface Props {
  sub: SubscriptionItem;
  onSelect: (sub: SubscriptionItem) => void;
  onExtend: (sub: SubscriptionItem) => void;
  onCancel: (sub: SubscriptionItem) => void;
}

export const SubscriptionCard: React.FC<Props> = ({ sub, onSelect, onExtend, onCancel }) => {
  const [showMenu, setShowMenu] = useState(false);

  const getStatusBadge = (status: string) => {
    switch (status) {
      case 'ACTIVE':
        return <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-100 text-emerald-800 border border-emerald-200">ACTIVE</span>;
      case 'IN_GRACE_PERIOD':
        return <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-amber-100 text-amber-800 border border-amber-200">IN GRACE PERIOD</span>;
      case 'CANCEL_SCHEDULED':
        return <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-purple-100 text-purple-800 border border-purple-200">CANCEL SCHEDULED</span>;
      case 'PAST_DUE':
        return <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-rose-100 text-rose-800 border border-rose-200">PAST DUE</span>;
      default:
        return <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">{status}</span>;
    }
  };

  return (
    <div
      onClick={() => onSelect(sub)}
      className="group relative p-4 rounded-2xl bg-white border border-slate-200/80 hover:border-blue-400 hover:shadow-md transition-all duration-200 cursor-pointer flex flex-col justify-between"
    >
      <div>
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2.5">
            <div className="w-10 h-10 rounded-xl bg-blue-50 border border-blue-100 flex items-center justify-center text-blue-700 font-bold text-sm">
              {sub.companyName ? sub.companyName.charAt(0).toUpperCase() : 'T'}
            </div>
            <div>
              <h3 className="text-sm font-bold text-slate-900 group-hover:text-blue-600 transition-colors">
                {sub.companyName || `Tenant Company #${sub.companyId || sub.subscriptionId}`}
              </h3>
              <p className="text-[11px] text-slate-500 font-mono">
                Sub #{sub.subscriptionId} · {sub.planCode || 'CUSTOM_TIER'}
              </p>
            </div>
          </div>
          <div className="flex items-center gap-1.5" onClick={(e) => e.stopPropagation()}>
            {getStatusBadge(sub.status)}
            <div className="relative">
              <button
                type="button"
                onClick={() => setShowMenu(!showMenu)}
                className="p-1 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100"
              >
                <MoreVertical className="w-4 h-4" />
              </button>
              {showMenu && (
                <div className="absolute right-0 mt-1 w-44 bg-white rounded-xl shadow-lg border border-slate-200 py-1 z-20">
                  <button
                    type="button"
                    onClick={() => { setShowMenu(false); onExtend(sub); }}
                    className="w-full text-left px-3 py-1.5 text-xs text-slate-700 hover:bg-slate-50 font-medium"
                  >
                    Extend Grace Period
                  </button>
                  <button
                    type="button"
                    onClick={() => { setShowMenu(false); onCancel(sub); }}
                    className="w-full text-left px-3 py-1.5 text-xs text-rose-600 hover:bg-rose-50 font-medium"
                  >
                    Cancel Subscription
                  </button>
                </div>
              )}
            </div>
          </div>
        </div>

        {sub.statusDescription && (
          <div className="mt-3 p-2.5 rounded-xl bg-slate-50 border border-slate-100 text-xs text-slate-600 flex items-start gap-2">
            <AlertCircle className="w-4 h-4 text-amber-500 shrink-0 mt-0.5" />
            <span className="line-clamp-2">{sub.statusDescription}</span>
          </div>
        )}

        <div className="mt-3 grid grid-cols-2 gap-2 text-[11px] text-slate-500">
          <div className="flex items-center gap-1.5">
            <Building2 className="w-3.5 h-3.5 text-slate-400" />
            <span>Company ID: {sub.companyId || 'N/A'}</span>
          </div>
          <div className="flex items-center gap-1.5">
            <Calendar className="w-3.5 h-3.5 text-slate-400" />
            <span>Renewal: {sub.currentPeriodEnd ? new Date(sub.currentPeriodEnd).toLocaleDateString() : 'Active'}</span>
          </div>
        </div>
      </div>

      {sub.gracePeriodExpiresAt && (
        <div className="mt-3 pt-2.5 border-t border-slate-100 flex items-center justify-between text-[11px]">
          <span className="text-amber-700 font-medium flex items-center gap-1">
            <ShieldAlert className="w-3.5 h-3.5" /> Grace expires:
          </span>
          <span className="font-mono text-slate-700">{new Date(sub.gracePeriodExpiresAt).toLocaleDateString()}</span>
        </div>
      )}
    </div>
  );
};
