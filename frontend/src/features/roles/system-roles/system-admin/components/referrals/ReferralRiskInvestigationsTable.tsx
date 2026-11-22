import React from 'react';
import { ReferralInvestigationItem } from '../../types/system-admin-referrals.types';
import { AlertOctagon, ShieldAlert, RefreshCw } from 'lucide-react';

interface ReferralRiskInvestigationsTableProps {
  investigations: ReferralInvestigationItem[];
  onAction: (caseId: string, action: string) => Promise<void>;
  onRunSweep?: () => void;
}

export const ReferralRiskInvestigationsTable: React.FC<ReferralRiskInvestigationsTableProps> = ({
  investigations,
  onAction,
  onRunSweep,
}) => {
  return (
    <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
        <div className="flex items-center gap-2">
          <AlertOctagon className="w-5 h-5 text-rose-600" />
          <div>
            <h3 className="text-sm font-bold text-slate-800">Fraud &amp; Anti-Sybil Investigation Queue</h3>
            <p className="text-xs text-slate-500">Heuristic fraud detection: IP velocity, device fingerprints, self-referrals</p>
          </div>
        </div>
        {onRunSweep && (
          <button
            type="button"
            onClick={onRunSweep}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-rose-700 bg-rose-50 hover:bg-rose-100 rounded-lg transition-colors cursor-pointer border border-rose-200/60"
          >
            <RefreshCw className="w-3.5 h-3.5" /> Run Risk Detection Sweep
          </button>
        )}
      </div>

      {(investigations || []).length === 0 ? (
        <div className="py-12 text-center text-slate-400 text-xs">
          <ShieldAlert className="w-8 h-8 text-emerald-400 mx-auto mb-2" />
          Zero suspicious fraud or collusion cases detected. All network signals clear.
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                <th className="py-2.5 px-3">Case ID</th>
                <th className="py-2.5 px-3">Referrer</th>
                <th className="py-2.5 px-3">Candidate</th>
                <th className="py-2.5 px-3">Anomaly Reason</th>
                <th className="py-2.5 px-3">Risk Score</th>
                <th className="py-2.5 px-3 text-right">Resolution Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {investigations.map((inv) => (
                <tr key={inv.caseId} className="hover:bg-slate-50/60">
                  <td className="py-3 px-3 font-mono font-bold text-slate-800">{inv.caseId}</td>
                  <td className="py-3 px-3">
                    <p className="font-semibold text-slate-800">{inv.referrerName}</p>
                    <p className="text-[10px] text-slate-400 font-mono">{inv.referrerEmail}</p>
                  </td>
                  <td className="py-3 px-3 font-medium text-slate-700">{inv.candidateName}</td>
                  <td className="py-3 px-3 text-rose-700 font-medium">{inv.anomalyReason}</td>
                  <td className="py-3 px-3">
                    <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                      inv.riskSeverity === 'CRITICAL' ? 'bg-rose-100 text-rose-800' : 'bg-amber-100 text-amber-800'
                    }`}>
                      Score: {inv.riskScore}/100
                    </span>
                  </td>
                  <td className="py-3 px-3 text-right space-x-1.5">
                    <button
                      type="button"
                      onClick={() => onAction(inv.caseId, 'FREEZE')}
                      className="px-2.5 py-1 rounded-lg bg-rose-50 text-rose-700 font-bold hover:bg-rose-100 cursor-pointer transition-colors"
                    >
                      Freeze
                    </button>
                    <button
                      type="button"
                      onClick={() => onAction(inv.caseId, 'DISMISS')}
                      className="px-2.5 py-1 rounded-lg bg-slate-100 text-slate-600 font-bold hover:bg-slate-200 cursor-pointer transition-colors"
                    >
                      Clear
                    </button>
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
