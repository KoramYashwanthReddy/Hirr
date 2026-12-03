import React, { useState } from 'react';
import { ShieldAlert, ShieldCheck, Power, AlertTriangle } from 'lucide-react';
import {
  EmergencyControlStatus,
  UpdateEmergencyControlPayload,
} from '../../../types/system-admin-automations.types';

interface Props {
  status: EmergencyControlStatus | null;
  loading: boolean;
  updating: boolean;
  onUpdateControl: (payload: UpdateEmergencyControlPayload) => Promise<unknown>;
  onRefresh: () => void;
}

export const EmergencyControlsPanel: React.FC<Props> = ({
  status,
  loading,
  updating,
  onUpdateControl,
}) => {
  const [reason, setReason] = useState('');
  const [showConfirm, setShowConfirm] = useState(false);

  const isKillSwitchActive = status?.globalKillSwitchActive ?? false;

  const handleToggleGlobal = async () => {
    if (!reason.trim()) return;
    await onUpdateControl({
      globalKillSwitchActive: !isKillSwitchActive,
      reason: reason.trim(),
    });
    setReason('');
    setShowConfirm(false);
  };

  const actionTypes = [
    { key: 'SEND_EMAIL', label: 'Email Dispatcher' },
    { key: 'SEND_NOTIFICATION', label: 'Push Notifications' },
    { key: 'TRIGGER_WEBHOOK', label: 'Outbound Webhooks' },
    { key: 'UPDATE_APPLICATION_STATUS', label: 'Status Mutations' },
  ];

  return (
    <div className="space-y-6">
      {/* Master Global Kill Switch */}
      <div className={`p-6 rounded-2xl border ${
        isKillSwitchActive ? 'bg-rose-50/70 border-rose-300' : 'bg-white border-slate-200/90 shadow-xs'
      }`}>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-4 border-b border-slate-200/60">
          <div className="flex items-center gap-3">
            <div className={`p-3 rounded-2xl ${isKillSwitchActive ? 'bg-rose-100 text-rose-700' : 'bg-slate-100 text-slate-700'}`}>
              <ShieldAlert className="w-6 h-6" />
            </div>
            <div>
              <h3 className="font-bold text-base text-slate-900 font-space-grotesk">Global Platform Kill Switch</h3>
              <p className="text-xs text-slate-500 mt-0.5">Immediately halts all automation workers, event dispatches, and scheduled action queues</p>
            </div>
          </div>

          <button
            type="button"
            disabled={updating}
            onClick={() => setShowConfirm(true)}
            className={`px-4 py-2 text-xs font-bold rounded-xl shadow-xs inline-flex items-center gap-1.5 cursor-pointer transition-colors ${
              isKillSwitchActive
                ? 'bg-emerald-600 hover:bg-emerald-700 text-white'
                : 'bg-rose-600 hover:bg-rose-700 text-white'
            }`}
          >
            <Power className="w-4 h-4" />
            {isKillSwitchActive ? 'Disengage Kill Switch' : 'Engage Emergency Halt'}
          </button>
        </div>

        {showConfirm && (
          <div className="mt-4 p-4 rounded-xl bg-white border border-rose-200 text-xs space-y-3">
            <div className="font-bold text-slate-800 flex items-center gap-2">
              <AlertTriangle className="w-4 h-4 text-amber-600" />
              <span>Provide Justification Reason for Audit Trail</span>
            </div>
            <input
              type="text"
              required
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="e.g. Incident INC-409: Throttling downstream webhook provider"
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowConfirm(false)}
                className="px-3.5 py-1.5 rounded-lg border border-slate-200 text-slate-600 hover:bg-slate-50"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={!reason.trim() || updating}
                onClick={handleToggleGlobal}
                className="px-3.5 py-1.5 rounded-lg bg-rose-600 hover:bg-rose-700 text-white font-bold disabled:opacity-50"
              >
                Confirm {isKillSwitchActive ? 'Disengagement' : 'Emergency Stop'}
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Targeted Action-Type Safety Controls */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6 space-y-4">
        <div>
          <h4 className="font-bold text-sm text-slate-900">Targeted Action Safety Overrides</h4>
          <p className="text-xs text-slate-500 mt-0.5">Selectively disable specific action execution channels while leaving other automation pathways live</p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 pt-2">
          {actionTypes.map((act) => {
            const isDisabled = status?.disabledActionTypes?.includes(act.key) ?? false;
            return (
              <div key={act.key} className="p-4 rounded-xl border border-slate-200/80 bg-slate-50/50 flex flex-col justify-between gap-3 text-xs">
                <div>
                  <div className="font-bold text-slate-900">{act.label}</div>
                  <div className="font-mono text-[10px] text-slate-500">{act.key}</div>
                </div>
                <div className="flex items-center justify-between pt-2 border-t border-slate-200/60">
                  <span className={`font-bold text-[10px] uppercase ${isDisabled ? 'text-rose-600' : 'text-emerald-600'}`}>
                    {isDisabled ? 'DISABLED' : 'OPERATIONAL'}
                  </span>
                  <button
                    type="button"
                    disabled={updating}
                    onClick={() => onUpdateControl({ actionType: act.key, actionTypeDisabled: !isDisabled, reason: 'Selective safety toggle' })}
                    className={`px-2.5 py-1 rounded-lg text-[10px] font-bold cursor-pointer ${
                      isDisabled ? 'bg-emerald-50 text-emerald-700 border border-emerald-200' : 'bg-rose-50 text-rose-700 border border-rose-200'
                    }`}
                  >
                    {isDisabled ? 'Enable' : 'Halt'}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
};
