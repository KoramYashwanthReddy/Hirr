import React from 'react';
import type { RiskFindingItem, RiskHistoryItem } from '../../../types/access-risk.types';

interface Props {
  finding: RiskFindingItem | null;
  history: RiskHistoryItem[];
  onClose: () => void;
}

export const AccessRiskHistoryDrawer: React.FC<Props> = ({ finding, history, onClose }) => {
  if (!finding) {
    return null;
  }

  return (
    <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-800 dark:bg-slate-900">
      <div className="flex items-center justify-between border-b border-slate-200 pb-2 dark:border-slate-800">
        <div>
          <h4 className="text-sm font-semibold text-slate-900 dark:text-white">
            Finding #{finding.id} Audit Trail ({finding.riskCategory})
          </h4>
          <p className="text-xs text-slate-500">
            Evidence: {finding.evidenceJson} · Recommended: {finding.recommendedAction}
          </p>
        </div>
        <button
          type="button"
          onClick={onClose}
          className="rounded border border-slate-300 px-2.5 py-1 text-xs hover:bg-slate-50 dark:border-slate-700"
        >
          Close
        </button>
      </div>
      <ul className="mt-3 max-h-56 space-y-2 overflow-y-auto text-xs">
        {history.map((h) => (
          <li key={h.id} className="rounded-lg bg-slate-50 p-2.5 dark:bg-slate-800/60">
            <div className="flex items-center justify-between font-medium text-slate-800 dark:text-slate-100">
              <span>{h.eventType} ({h.previousStatus ?? 'NEW'} → {h.newStatus})</span>
              <span className="text-slate-500">{new Date(h.createdAt).toLocaleString()}</span>
            </div>
            <p className="mt-1 text-slate-600 dark:text-slate-300">
              Actor: {h.actorUsername} · {h.details}
            </p>
          </li>
        ))}
      </ul>
    </div>
  );
};
