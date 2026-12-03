import React from 'react';
import { useJmlLifecycle } from '../../hooks/useJmlLifecycle';
import { IamGovernanceNavStrip } from '../../components/security/iam/IamGovernanceNavStrip';
import { JmlDashboardCards } from '../../components/security/iam/JmlDashboardCards';
import { JmlCaseCreateForm } from '../../components/security/iam/JmlCaseCreateForm';
import { JmlCasesTable } from '../../components/security/iam/JmlCasesTable';
import { JmlHistoryDrawer } from '../../components/security/iam/JmlHistoryDrawer';

interface Props {
  readOnly?: boolean;
}

export const JmlLifecycleSection: React.FC<Props> = ({ readOnly = false }) => {
  const {
    dashboard, cases, history, historyCaseId,
    tenantFilter, setTenantFilter, typeFilter, setTypeFilter, statusFilter, setStatusFilter,
    loading, busy, error, feedback, permissionDenied, loadAll,
    createCase, approveCase, rejectCase, executeCase, verifyCase, inspectHistory, clearHistory,
  } = useJmlLifecycle();

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold font-space-grotesk text-slate-900">Joiner-Mover-Leaver Lifecycle</h1>
          <p className="mt-1 text-xs text-slate-500">
            Centralized onboarding, role/department transitions, obsolete access revocation, and offboarding verification.
          </p>
        </div>
        <div className="flex items-center gap-2 text-xs">
          <input
            type="number"
            min={1}
            placeholder="Tenant ID (optional)"
            aria-label="Filter by Tenant ID"
            value={tenantFilter ?? ''}
            onChange={(e) => setTenantFilter(e.target.value ? Number(e.target.value) : null)}
            className="w-40 rounded-xl border border-slate-200 bg-white px-3 py-1.5"
          />
          <button type="button" disabled={busy || loading} onClick={() => void loadAll()} className="rounded-xl border border-slate-200 bg-white px-3 py-1.5 font-semibold text-slate-700 hover:bg-slate-50">
            Refresh
          </button>
        </div>
      </div>

      <IamGovernanceNavStrip />

      {readOnly && (
        <div role="note" className="rounded-xl border border-blue-200 bg-blue-50 p-3 text-xs font-medium text-blue-900">
          Read-only oversight mode: Audit and Compliance roles can inspect JML cases, access diffs, tasks, and execution timelines.
        </div>
      )}
      {permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs font-medium text-red-800">Access denied (403): Insufficient authority for this JML lifecycle action.</div>}
      {error && !permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">{error}</div>}
      {feedback && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs font-medium text-emerald-800">{feedback}</div>}

      <JmlDashboardCards dashboard={dashboard} />
      <JmlCaseCreateForm busy={busy} readOnly={readOnly} onCreate={createCase} />
      <JmlHistoryDrawer selectedCaseId={historyCaseId} entries={history} onClose={clearHistory} />
      <JmlCasesTable
        cases={cases}
        loading={loading}
        busy={busy}
        readOnly={readOnly}
        typeFilter={typeFilter}
        statusFilter={statusFilter}
        onTypeFilter={setTypeFilter}
        onStatusFilter={setStatusFilter}
        onApprove={approveCase}
        onReject={rejectCase}
        onExecute={executeCase}
        onVerify={verifyCase}
        onHistory={inspectHistory}
      />
    </div>
  );
};
