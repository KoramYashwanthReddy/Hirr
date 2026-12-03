import React from 'react';
import { useTemporalAccess } from '../../hooks/useTemporalAccess';
import { IamGovernanceNavStrip } from '../../components/security/iam/IamGovernanceNavStrip';
import { TemporalAccessDashboardCards } from '../../components/security/iam/TemporalAccessDashboardCards';
import { TemporalAccessCreateForm } from '../../components/security/iam/TemporalAccessCreateForm';
import { TemporalAccessTable } from '../../components/security/iam/TemporalAccessTable';
import { TemporalAccessHistoryDrawer } from '../../components/security/iam/TemporalAccessHistoryDrawer';

interface Props {
  readOnly?: boolean;
}

export const TemporalAccessSection: React.FC<Props> = ({ readOnly = false }) => {
  const {
    dashboard, items, selectedHistory, selectedHistoryId, decision,
    tenantFilter, setTenantFilter, statusFilter, setStatusFilter, tierFilter, setTierFilter,
    loading, busy, error, feedback, permissionDenied,
    loadAll, createRequest, approveRequest, rejectRequest, renewRequest, revokeRequest, cancelRequest,
    inspectHistory, evaluateDecision, clearHistory,
  } = useTemporalAccess();

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold font-space-grotesk text-slate-900">Temporary Access Management</h1>
          <p className="mt-1 text-xs text-slate-500">
            Govern time-bound role and permission assignments with policy duration limits, independent approval, and UTC lifecycle enforcement.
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
          Read-only oversight mode: Audit and Compliance roles can inspect temporal access records, evaluate decisions, and review lifecycle history.
        </div>
      )}
      {permissionDenied && (
        <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs font-medium text-red-800">
          Access denied (403): Insufficient authority for this temporal access action.
        </div>
      )}
      {error && !permissionDenied && (
        <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">
          {error}
        </div>
      )}
      {feedback && (
        <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs font-medium text-emerald-800">
          {feedback}
        </div>
      )}

      <TemporalAccessDashboardCards dashboard={dashboard} />
      <TemporalAccessCreateForm busy={busy} readOnly={readOnly} onCreate={createRequest} />
      <TemporalAccessHistoryDrawer
        selectedId={selectedHistoryId}
        entries={selectedHistory}
        decision={decision}
        onCloseHistory={clearHistory}
      />
      <TemporalAccessTable
        items={items}
        loading={loading}
        busy={busy}
        readOnly={readOnly}
        statusFilter={statusFilter}
        tierFilter={tierFilter}
        onStatusFilter={setStatusFilter}
        onTierFilter={setTierFilter}
        onApprove={approveRequest}
        onReject={rejectRequest}
        onRenew={renewRequest}
        onRevoke={revokeRequest}
        onCancel={cancelRequest}
        onHistory={inspectHistory}
        onEvaluate={evaluateDecision}
      />
    </div>
  );
};
