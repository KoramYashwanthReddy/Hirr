import React from 'react';
import { useSodGovernance } from '../../hooks/useSodGovernance';
import { IamGovernanceNavStrip } from '../../components/security/iam/IamGovernanceNavStrip';
import { SodDashboardCards } from '../../components/security/iam/SodDashboardCards';
import { SodConflictMatrixPanel } from '../../components/security/iam/SodConflictMatrixPanel';
import { SodActionRequestsPanel } from '../../components/security/iam/SodActionRequestsPanel';
import { SodHistoryDrawer } from '../../components/security/iam/SodHistoryDrawer';

interface Props {
  readOnly?: boolean;
}

export const SodGovernanceSection: React.FC<Props> = ({ readOnly = false }) => {
  const {
    dashboard, phase09, actions, rules, requests, conflicts, history, historyReqId,
    tenantFilter, setTenantFilter, statusFilter, setStatusFilter,
    loading, busy, error, feedback, permissionDenied, loadAll,
    createRule, createRequest, approveRequest, executeRequest, remediateConflict,
    inspectHistory, clearHistory,
  } = useSodGovernance();

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold font-space-grotesk text-slate-900">Separation of Duties &amp; Dual Control</h1>
          <p className="mt-1 text-xs text-slate-500">
            Enforce static, dynamic, and historical SoD conflict rules, maker-checker quorum approvals, and Phase 09 readiness gates.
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
          Read-only oversight mode: Audit and Compliance roles can inspect SoD rules, conflicts, dual-control requests, and audit timelines.
        </div>
      )}
      {permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs font-medium text-red-800">Access denied (403): Insufficient authority for this SoD governance action.</div>}
      {error && !permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">{error}</div>}
      {feedback && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs font-medium text-emerald-800">{feedback}</div>}

      <SodDashboardCards dashboard={dashboard} phase09={phase09} />
      <SodHistoryDrawer selectedRequestId={historyReqId} entries={history} onClose={clearHistory} />
      <SodActionRequestsPanel
        actions={actions}
        requests={requests}
        loading={loading}
        busy={busy}
        readOnly={readOnly}
        statusFilter={statusFilter}
        onStatusFilter={setStatusFilter}
        onCreateRequest={createRequest}
        onApprove={approveRequest}
        onExecute={executeRequest}
        onHistory={inspectHistory}
      />
      <SodConflictMatrixPanel
        rules={rules}
        conflicts={conflicts}
        busy={busy}
        readOnly={readOnly}
        onCreateRule={createRule}
        onRemediate={remediateConflict}
      />
    </div>
  );
};
