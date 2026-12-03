import React, { useState } from 'react';
import type { FindingActionPayload, FindingStatus, RiskFindingItem } from '../../../types/access-risk.types';

interface Props {
  findings: RiskFindingItem[];
  busy: boolean;
  readOnly: boolean;
  onSelectHistory: (finding: RiskFindingItem) => void;
  onAction: (
    findingId: number,
    action:
      | 'assign'
      | 'verify'
      | 'request-remediation'
      | 'approve-remediation'
      | 'execute-remediation'
      | 'false-positive'
      | 'reopen',
    payload: FindingActionPayload,
  ) => Promise<void>;
}

const STATUS_STYLE: Record<FindingStatus, string> = {
  SUSPECTED: 'bg-amber-100 text-amber-800 dark:bg-amber-900/40 dark:text-amber-300',
  VERIFIED: 'bg-blue-100 text-blue-800 dark:bg-blue-900/40 dark:text-blue-300',
  INVESTIGATING: 'bg-sky-100 text-sky-800 dark:bg-sky-900/40 dark:text-sky-300',
  REMEDIATION_PENDING: 'bg-purple-100 text-purple-800 dark:bg-purple-900/40 dark:text-purple-300',
  REMEDIATION_APPROVED: 'bg-indigo-100 text-indigo-800 dark:bg-indigo-900/40 dark:text-indigo-300',
  REMEDIATION_BLOCKED: 'bg-orange-100 text-orange-800 dark:bg-orange-900/40 dark:text-orange-300',
  REMEDIATED: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-900/40 dark:text-emerald-300',
  RESOLVED_FALSE_POSITIVE: 'bg-slate-200 text-slate-700 dark:bg-slate-800 dark:text-slate-300',
  REOPENED: 'bg-rose-100 text-rose-800 dark:bg-rose-900/40 dark:text-rose-300',
};

export const AccessRiskFindingsTable: React.FC<Props> = ({
  findings,
  busy,
  readOnly,
  onSelectHistory,
  onAction,
}) => {
  const [notes, setNotes] = useState('Reviewed via Module 48 Access Risk Console');
  const [assignUserId, setAssignUserId] = useState('');

  if (findings.length === 0) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-6 text-center text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-400">
        No access risk findings match the selected filters.
      </div>
    );
  }

  return (
    <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
      {!readOnly && (
        <div className="mb-3 flex flex-wrap items-center gap-2 text-xs">
          <input
            type="text"
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Action justification / notes"
            className="min-w-[240px] flex-1 rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
          />
          <input
            type="number"
            value={assignUserId}
            onChange={(e) => setAssignUserId(e.target.value)}
            placeholder="Assignee User ID (optional)"
            className="w-44 rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
          />
        </div>
      )}

      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead className="border-b border-slate-200 text-slate-500 dark:border-slate-800 dark:text-slate-400">
            <tr>
              <th className="py-2 pr-3">Category & Severity</th>
              <th className="py-2 pr-3">Principal / Target</th>
              <th className="py-2 pr-3">Telemetry</th>
              <th className="py-2 pr-3">Status</th>
              <th className="py-2">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800/70">
            {findings.map((f) => (
              <tr key={f.id} className="align-top">
                <td className="py-2.5 pr-3">
                  <div className="font-semibold text-slate-900 dark:text-white">{f.riskCategory}</div>
                  <div className="text-[11px] text-slate-500">{f.severity} · #{f.id}</div>
                </td>
                <td className="py-2.5 pr-3">
                  <div className="font-medium text-slate-800 dark:text-slate-200">
                    Principal #{f.principalId} ({f.targetType})
                  </div>
                  <div className="text-[11px] text-slate-500">{f.canonicalIdentifier}</div>
                </td>
                <td className="py-2.5 pr-3">
                  <span className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-[10px] dark:bg-slate-800">
                    {f.telemetryStatus}
                  </span>
                </td>
                <td className="py-2.5 pr-3">
                  <span className={`inline-block rounded-full px-2 py-0.5 text-[11px] font-medium ${STATUS_STYLE[f.status]}`}>
                    {f.status}
                  </span>
                </td>
                <td className="py-2.5">
                  <div className="flex flex-wrap gap-1.5">
                    <button
                      type="button"
                      onClick={() => onSelectHistory(f)}
                      className="rounded border border-slate-300 px-2 py-1 hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
                    >
                      History
                    </button>
                    {!readOnly && f.status !== 'REMEDIATED' && f.status !== 'RESOLVED_FALSE_POSITIVE' && (
                      <>
                        {assignUserId && (
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() =>
                              void onAction(f.id, 'assign', {
                                notes,
                                assignToUserId: Number(assignUserId),
                                expectedVersion: f.version,
                              })
                            }
                            className="rounded bg-slate-700 px-2 py-1 text-white hover:bg-slate-800 disabled:opacity-50"
                          >
                            Assign
                          </button>
                        )}
                        {(f.status === 'SUSPECTED' || f.status === 'INVESTIGATING' || f.status === 'REOPENED') && (
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => void onAction(f.id, 'verify', { notes, expectedVersion: f.version })}
                            className="rounded bg-blue-600 px-2 py-1 text-white hover:bg-blue-700 disabled:opacity-50"
                          >
                            Verify
                          </button>
                        )}
                        {f.status === 'VERIFIED' && (
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => void onAction(f.id, 'request-remediation', { notes, expectedVersion: f.version })}
                            className="rounded bg-purple-600 px-2 py-1 text-white hover:bg-purple-700 disabled:opacity-50"
                          >
                            Request Remediation
                          </button>
                        )}
                        {(f.status === 'REMEDIATION_PENDING' || f.status === 'VERIFIED') && (
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => void onAction(f.id, 'approve-remediation', { notes, expectedVersion: f.version })}
                            className="rounded bg-indigo-600 px-2 py-1 text-white hover:bg-indigo-700 disabled:opacity-50"
                          >
                            Approve
                          </button>
                        )}
                        {f.status === 'REMEDIATION_APPROVED' && (
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => void onAction(f.id, 'execute-remediation', { notes, expectedVersion: f.version })}
                            className="rounded bg-emerald-600 px-2 py-1 text-white hover:bg-emerald-700 disabled:opacity-50"
                          >
                            Execute
                          </button>
                        )}
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => void onAction(f.id, 'false-positive', { notes, expectedVersion: f.version })}
                          className="rounded border border-slate-300 px-2 py-1 hover:bg-slate-50 dark:border-slate-700"
                        >
                          False Positive
                        </button>
                      </>
                    )}
                    {!readOnly && (f.status === 'REMEDIATED' || f.status === 'RESOLVED_FALSE_POSITIVE' || f.status === 'REMEDIATION_BLOCKED') && (
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => void onAction(f.id, 'reopen', { notes, expectedVersion: f.version })}
                        className="rounded bg-rose-600 px-2 py-1 text-white hover:bg-rose-700 disabled:opacity-50"
                      >
                        Reopen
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
