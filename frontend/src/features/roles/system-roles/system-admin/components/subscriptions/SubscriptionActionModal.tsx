import React, { useState } from 'react';
import { X, AlertTriangle, Clock, Pause, Play, Sparkles } from 'lucide-react';
import { SubscriptionItem } from '../../types/system-admin-billing.types';

interface Props {
  sub: SubscriptionItem | null;
  mode: 'EXTEND' | 'CANCEL' | 'PAUSE' | 'RESUME' | 'EXTEND_TRIAL' | null;
  onClose: () => void;
  onConfirmExtend: (subId: number, days: number, reason: string) => Promise<void>;
  onConfirmCancel: (subId: number, immediate: boolean, reason: string) => Promise<void>;
  onConfirmPause?: (subId: number, reason: string) => Promise<void>;
  onConfirmResume?: (subId: number) => Promise<void>;
  onConfirmExtendTrial?: (subId: number, days: number) => Promise<void>;
}

export const SubscriptionActionModal: React.FC<Props> = ({
  sub,
  mode,
  onClose,
  onConfirmExtend,
  onConfirmCancel,
  onConfirmPause,
  onConfirmResume,
  onConfirmExtendTrial,
}) => {
  const [days, setDays] = useState(7);
  const [immediate, setImmediate] = useState(false);
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);

  if (!sub || !mode) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      if (mode === 'EXTEND') {
        await onConfirmExtend(sub.subscriptionId, days, reason || 'Administrative grace extension');
      } else if (mode === 'CANCEL') {
        await onConfirmCancel(sub.subscriptionId, immediate, reason || 'Administrative cancellation');
      } else if (mode === 'PAUSE' && onConfirmPause) {
        await onConfirmPause(sub.subscriptionId, reason || 'Administrative suspension');
      } else if (mode === 'RESUME' && onConfirmResume) {
        await onConfirmResume(sub.subscriptionId);
      } else if (mode === 'EXTEND_TRIAL' && onConfirmExtendTrial) {
        await onConfirmExtendTrial(sub.subscriptionId, days);
      }
      onClose();
    } finally {
      setSubmitting(false);
    }
  };

  const getHeaderInfo = () => {
    switch (mode) {
      case 'EXTEND':
        return { icon: Clock, title: 'Extend Grace Period', color: 'text-amber-600', btn: 'bg-amber-600 hover:bg-amber-700' };
      case 'CANCEL':
        return { icon: AlertTriangle, title: 'Cancel Subscription', color: 'text-rose-600', btn: 'bg-rose-600 hover:bg-rose-700' };
      case 'PAUSE':
        return { icon: Pause, title: 'Pause / Hold Subscription', color: 'text-slate-700', btn: 'bg-slate-800 hover:bg-slate-900' };
      case 'RESUME':
        return { icon: Play, title: 'Resume Subscription', color: 'text-emerald-600', btn: 'bg-emerald-600 hover:bg-emerald-700' };
      case 'EXTEND_TRIAL':
        return { icon: Sparkles, title: 'Extend Trial Period', color: 'text-blue-600', btn: 'bg-blue-600 hover:bg-blue-700' };
    }
  };

  const header = getHeaderInfo();
  const Icon = header.icon;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-xs">
      <div className="relative w-full max-w-md bg-white rounded-2xl shadow-xl border border-slate-200 overflow-hidden animate-in fade-in zoom-in-95 duration-150">
        <div className="flex items-center justify-between p-4 border-b border-slate-100 bg-slate-50/50">
          <div className="flex items-center gap-2">
            <Icon className={`w-5 h-5 ${header.color}`} />
            <h2 className="text-sm font-bold text-slate-900">{header.title}</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-4 space-y-4 text-xs">
          <div className="p-3 bg-slate-50 rounded-xl text-xs text-slate-600">
            <p className="font-semibold text-slate-800">
              Subscription #{sub.subscriptionId} — {sub.companyName || sub.userName || 'Subscriber'}
            </p>
            <p className="mt-0.5 text-slate-500 font-mono">Plan: {sub.planCode || sub.planName} · Status: {sub.status}</p>
          </div>

          {(mode === 'EXTEND' || mode === 'EXTEND_TRIAL') && (
            <div>
              <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
                Additional Days to Grant
              </label>
              <select
                value={days}
                onChange={(e) => setDays(Number(e.target.value))}
                className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
              >
                <option value={3}>3 Days</option>
                <option value={7}>7 Days (Standard)</option>
                <option value={14}>14 Days (Extended)</option>
                <option value={30}>30 Days (Maximum Policy)</option>
              </select>
            </div>
          )}

          {mode === 'CANCEL' && (
            <div className="space-y-2">
              <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider">Cancellation Timing</label>
              <div className="flex gap-4">
                <label className="flex items-center gap-2 text-xs text-slate-700 cursor-pointer">
                  <input
                    type="radio"
                    name="timing"
                    checked={!immediate}
                    onChange={() => setImmediate(false)}
                    className="text-blue-600"
                  />
                  <span>At Period End</span>
                </label>
                <label className="flex items-center gap-2 text-xs text-rose-700 cursor-pointer">
                  <input
                    type="radio"
                    name="timing"
                    checked={immediate}
                    onChange={() => setImmediate(true)}
                    className="text-rose-600"
                  />
                  <span>Immediate (Revoke Access)</span>
                </label>
              </div>
            </div>
          )}

          {mode !== 'RESUME' && (
            <div>
              <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
                Audit Reason / Justification
              </label>
              <textarea
                rows={3}
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder="Explain the justification for this administrative action..."
                className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
              />
            </div>
          )}

          <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
            <button
              type="button"
              onClick={onClose}
              className="px-3.5 py-2 rounded-xl text-xs font-semibold text-slate-600 hover:bg-slate-100 cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className={`px-4 py-2 rounded-xl text-xs font-semibold text-white shadow-xs cursor-pointer ${header.btn}`}
            >
              {submitting ? 'Processing...' : header.title}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
