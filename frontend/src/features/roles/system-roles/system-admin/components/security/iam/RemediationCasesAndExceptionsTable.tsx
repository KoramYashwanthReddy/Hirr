import React from 'react';
import type {
  GovernanceExceptionItem,
  RemediationCaseItem,
  RiskAcceptanceItem,
} from '../../../types/remediation-governance.types';

interface Props {
  cases: RemediationCaseItem[];
  exceptions: GovernanceExceptionItem[];
  acceptances: RiskAcceptanceItem[];
  busy: boolean;
  readOnly: boolean;
  onActOnCase: (id: number, action: 'submit-plan' | 'approve-plan' | 'execute' | 'verify' | 'reopen', version: number) => Promise<void>;
  onDecideException: (id: number, approved: boolean, version: number) => Promise<void>;
  onRevokeException: (id: number, version: number) => Promise<void>;
  onDecideRiskAcceptance: (id: number, approved: boolean, version: number) => Promise<void>;
  onSelectHistory: (c: RemediationCaseItem) => void;
}

export const RemediationCasesAndExceptionsTable: React.FC<Props> = ({
  cases,
  exceptions,
  acceptances,
  busy,
  readOnly,
  onActOnCase,
  onDecideException,
  onRevokeException,
  onDecideRiskAcceptance,
  onSelectHistory,
}) => (
  <div className="space-y-4">
    <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
      <h3 className="mb-2 text-sm font-semibold text-slate-900 dark:text-white">Remediation Cases ({cases.length})</h3>
      {cases.length === 0 ? (
        <p className="text-xs text-slate-500">No remediation cases found.</p>
      ) : (
        <div className="space-y-2 text-xs">
          {cases.map((c) => (
            <div key={c.id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-slate-50 p-2.5 dark:bg-slate-800/60">
              <div>
                <span className="font-semibold">{c.caseCode}</span> · Principal #{c.principalId} · {c.canonicalIdentifier} ·{' '}
                <span className="font-mono">{c.status}</span> ({c.severity})
              </div>
              <div className="flex flex-wrap gap-1.5">
                <button type="button" onClick={() => onSelectHistory(c)} className="rounded border border-slate-300 px-2 py-1 dark:border-slate-700">
                  History
                </button>
                {!readOnly && c.status === 'OPEN' && (
                  <button type="button" disabled={busy} onClick={() => void onActOnCase(c.id, 'submit-plan', c.version)} className="rounded bg-blue-600 px-2 py-1 text-white">
                    Submit Plan
                  </button>
                )}
                {!readOnly && (c.status === 'PLAN_SUBMITTED' || c.status === 'OPEN') && (
                  <button type="button" disabled={busy} onClick={() => void onActOnCase(c.id, 'approve-plan', c.version)} className="rounded bg-indigo-600 px-2 py-1 text-white">
                    Approve Plan
                  </button>
                )}
                {!readOnly && (c.status === 'PLAN_APPROVED' || c.status === 'ESCALATED') && (
                  <button type="button" disabled={busy} onClick={() => void onActOnCase(c.id, 'execute', c.version)} className="rounded bg-emerald-600 px-2 py-1 text-white">
                    Execute
                  </button>
                )}
                {!readOnly && c.status === 'EXECUTED' && (
                  <button type="button" disabled={busy} onClick={() => void onActOnCase(c.id, 'verify', c.version)} className="rounded bg-teal-600 px-2 py-1 text-white">
                    Verify Closure
                  </button>
                )}
                {!readOnly && c.status === 'VERIFIED_CLOSED' && (
                  <button type="button" disabled={busy} onClick={() => void onActOnCase(c.id, 'reopen', c.version)} className="rounded bg-rose-600 px-2 py-1 text-white">
                    Reopen
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>

    <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <h3 className="mb-2 text-sm font-semibold text-slate-900 dark:text-white">Governance Exceptions ({exceptions.length})</h3>
        {exceptions.length === 0 ? (
          <p className="text-xs text-slate-500">No exceptions recorded.</p>
        ) : (
          <div className="space-y-2 text-xs">
            {exceptions.map((ex) => (
              <div key={ex.id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-slate-50 p-2.5 dark:bg-slate-800/60">
                <div>
                  <span className="font-semibold">{ex.exceptionCode}</span> · {ex.canonicalIdentifier} ·{' '}
                  <span className="font-mono">{ex.status}</span>
                  <div className="text-[11px] text-slate-500">Control: {ex.compensatingControl}</div>
                </div>
                {!readOnly && (
                  <div className="flex gap-1.5">
                    {ex.status === 'REQUESTED' && (
                      <>
                        <button type="button" disabled={busy} onClick={() => void onDecideException(ex.id, true, ex.version)} className="rounded bg-emerald-600 px-2 py-1 text-white">
                          Approve
                        </button>
                        <button type="button" disabled={busy} onClick={() => void onDecideException(ex.id, false, ex.version)} className="rounded bg-rose-600 px-2 py-1 text-white">
                          Reject
                        </button>
                      </>
                    )}
                    {(ex.status === 'APPROVED' || ex.status === 'ACTIVE') && (
                      <button type="button" disabled={busy} onClick={() => void onRevokeException(ex.id, ex.version)} className="rounded bg-orange-600 px-2 py-1 text-white">
                        Revoke
                      </button>
                    )}
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <h3 className="mb-2 text-sm font-semibold text-slate-900 dark:text-white">Formal Risk Acceptances ({acceptances.length})</h3>
        {acceptances.length === 0 ? (
          <p className="text-xs text-slate-500">No risk acceptances recorded.</p>
        ) : (
          <div className="space-y-2 text-xs">
            {acceptances.map((ra) => (
              <div key={ra.id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-slate-50 p-2.5 dark:bg-slate-800/60">
                <div>
                  <span className="font-semibold">{ra.acceptanceCode}</span> · {ra.residualRiskLevel} ·{' '}
                  <span className="font-mono">{ra.status}</span>
                </div>
                {!readOnly && ra.status === 'PENDING_APPROVAL' && (
                  <div className="flex gap-1.5">
                    <button type="button" disabled={busy} onClick={() => void onDecideRiskAcceptance(ra.id, true, ra.version)} className="rounded bg-emerald-600 px-2 py-1 text-white">
                      Accept
                    </button>
                    <button type="button" disabled={busy} onClick={() => void onDecideRiskAcceptance(ra.id, false, ra.version)} className="rounded bg-rose-600 px-2 py-1 text-white">
                      Reject
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  </div>
);
