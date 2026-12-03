import React from 'react';
import type { RemediationCaseItem, RemediationHistoryItem } from '../../../types/remediation-governance.types';

interface Props {
  remediationCase: RemediationCaseItem | null;
  history: RemediationHistoryItem[];
  onClose: () => void;
}

export const RemediationHistoryDrawer: React.FC<Props> = ({ remediationCase, history, onClose }) => {
  if (!remediationCase) return null;

  return (
    <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-800 dark:bg-slate-900">
      <div className="flex items-center justify-between border-b border-slate-200 pb-2 dark:border-slate-800">
        <div>
          <h4 className="text-sm font-semibold text-slate-900 dark:text-white">
            {remediationCase.caseCode} Governance Decisions & Audit Trail
          </h4>
          <p className="text-xs text-slate-500">
            Target: {remediationCase.canonicalIdentifier} · Reopens: {remediationCase.reopenCount}
          </p>
        </div>
        <button type="button" onClick={onClose} className="rounded border border-slate-300 px-2.5 py-1 text-xs dark:border-slate-700">
          Close
        </button>
      </div>
      <ul className="mt-3 max-h-52 space-y-2 overflow-y-auto text-xs">
        {history.map((h) => (
          <li key={h.id} className="rounded-lg bg-slate-50 p-2.5 dark:bg-slate-800/60">
            <div className="flex items-center justify-between font-medium">
              <span>{h.eventType} ({h.previousStatus ?? 'NEW'} → {h.newStatus})</span>
              <span className="text-slate-500">{new Date(h.createdAt).toLocaleString()}</span>
            </div>
            <p className="mt-1 text-slate-600 dark:text-slate-300">Actor: {h.actorUsername} · {h.details}</p>
          </li>
        ))}
      </ul>
    </div>
  );
};
