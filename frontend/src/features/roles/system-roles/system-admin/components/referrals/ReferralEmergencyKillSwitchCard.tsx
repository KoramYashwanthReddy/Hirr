import React, { useState } from 'react';
import { ReferralKillSwitchState } from '../../types/system-admin-referrals.types';
import { ShieldAlert, AlertTriangle, Power, RotateCcw } from 'lucide-react';

interface ReferralEmergencyKillSwitchCardProps {
  state: ReferralKillSwitchState | null;
  onToggle: (activate: boolean, reason: string) => Promise<void>;
}

export const ReferralEmergencyKillSwitchCard: React.FC<ReferralEmergencyKillSwitchCardProps> = ({ state, onToggle }) => {
  const [reason, setReason] = useState('');
  const [loading, setLoading] = useState(false);
  const isActive = state?.globalKillSwitchActive ?? false;

  const handleAction = async (activate: boolean) => {
    if (activate && !reason.trim()) return;
    setLoading(true);
    await onToggle(activate, reason.trim() || 'Manual administrative toggle');
    setLoading(false);
    setReason('');
  };

  return (
    <div className={`p-6 rounded-2xl border shadow-sm space-y-4 ${
      isActive ? 'bg-rose-50 border-rose-300' : 'bg-white border-slate-200/80'
    }`}>
      <div className="flex items-center justify-between pb-3 border-b border-slate-100">
        <div className="flex items-center gap-2.5">
          <ShieldAlert className={`w-6 h-6 ${isActive ? 'text-rose-600 animate-pulse' : 'text-slate-500'}`} />
          <div>
            <h3 className="text-sm font-bold text-slate-900">Emergency Referral System Kill Switch</h3>
            <p className="text-xs text-slate-500">Instantly halt referral attribution, freeze disbursements, and protect liquidity</p>
          </div>
        </div>
        <span className={`px-3 py-1 rounded-full text-xs font-extrabold ${
          isActive ? 'bg-rose-600 text-white' : 'bg-emerald-50 text-emerald-700 border border-emerald-200'
        }`}>
          {isActive ? 'HALT ENGAGED' : 'SYSTEM ARMED & ACTIVE'}
        </span>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 text-xs">
        <div className="p-3.5 rounded-xl bg-slate-50/80 border border-slate-200/60">
          <span className="text-slate-400 block text-[10px] uppercase font-bold">Referral Submissions</span>
          <p className="font-bold text-slate-800 mt-1">{isActive ? 'BLOCKED' : 'ALLOWING INBOUND'}</p>
        </div>
        <div className="p-3.5 rounded-xl bg-slate-50/80 border border-slate-200/60">
          <span className="text-slate-400 block text-[10px] uppercase font-bold">Payout Disbursements</span>
          <p className="font-bold text-slate-800 mt-1">{state?.payoutFreezeActive || isActive ? 'FROZEN' : 'NORMAL (T+30)'}</p>
        </div>
        <div className="p-3.5 rounded-xl bg-slate-50/80 border border-slate-200/60">
          <span className="text-slate-400 block text-[10px] uppercase font-bold">Last State Change</span>
          <p className="font-mono text-slate-600 mt-1">{state?.lastToggledAt || 'No triggers recorded'}</p>
        </div>
      </div>

      <div className="pt-2 flex flex-col sm:flex-row items-center gap-3">
        {!isActive ? (
          <>
            <input
              type="text"
              required
              placeholder="Mandatory incident justification (e.g. Sybil ring attack detected)..."
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              className="flex-1 px-3 py-2 rounded-xl border border-rose-200 text-xs bg-white focus:ring-2 focus:ring-rose-500"
            />
            <button
              type="button"
              disabled={loading || !reason.trim()}
              onClick={() => handleAction(true)}
              className="px-4 py-2 rounded-xl bg-rose-600 text-white font-bold text-xs hover:bg-rose-700 flex items-center gap-1.5 cursor-pointer disabled:opacity-50 transition-colors shadow-xs"
            >
              <Power className="w-4 h-4" /> Trigger Immediate Kill Switch
            </button>
          </>
        ) : (
          <button
            type="button"
            disabled={loading}
            onClick={() => handleAction(false)}
            className="px-4 py-2 rounded-xl bg-emerald-600 text-white font-bold text-xs hover:bg-emerald-700 flex items-center gap-1.5 cursor-pointer transition-colors shadow-xs"
          >
            <RotateCcw className="w-4 h-4" /> Disengage Kill Switch &amp; Restore Normal Operations
          </button>
        )}
      </div>
    </div>
  );
};
