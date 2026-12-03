import React from 'react';
import { usePrivilegedAccess } from '../../hooks/usePrivilegedAccess';
import { IamGovernanceNavStrip } from '../../components/security/iam/IamGovernanceNavStrip';
import { PamDashboardCards } from '../../components/security/iam/PamDashboardCards';
import { PamEligibilityPanel } from '../../components/security/iam/PamEligibilityPanel';
import { PamSessionCreateForm } from '../../components/security/iam/PamSessionCreateForm';
import { PamSessionsTable } from '../../components/security/iam/PamSessionsTable';
import { PamHistoryDrawer } from '../../components/security/iam/PamHistoryDrawer';

interface Props {
  readOnly?: boolean;
}

export const PrivilegedAccessSection: React.FC<Props> = ({ readOnly = false }) => {
  const {
    dashboard, eligibilities, sessions, history, historySessionId, decision, issuedStepUp,
    tenantFilter, setTenantFilter, statusFilter, setStatusFilter, modeFilter, setModeFilter,
    loading, busy, error, feedback, permissionDenied, loadAll,
    createEligibility, revokeEligibility, requestElevation, decideApproval,
    verifyStepUpForSession, activateSession, revokeSession, reviewEmergency,
    evaluateSession, inspectHistory, clearHistory,
  } = usePrivilegedAccess();

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold font-space-grotesk text-slate-900">Privileged Access (JIT &amp; Break-Glass)</h1>
          <p className="mt-1 text-xs text-slate-500">
            Govern privileged eligibilities, quorum approvals, bound step-up activation, break-glass sessions, and post-emergency reviews.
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
          Read-only oversight mode: Audit and Compliance roles can inspect eligibilities, privileged sessions, decision evaluations, and audit timelines.
        </div>
      )}
      {permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs font-medium text-red-800">Access denied (403): Insufficient authority for this privileged access action.</div>}
      {error && !permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">{error}</div>}
      {feedback && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs font-medium text-emerald-800">{feedback}</div>}

      <PamDashboardCards dashboard={dashboard} />
      <PamEligibilityPanel eligibilities={eligibilities} busy={busy} readOnly={readOnly} onCreate={createEligibility} onRevoke={revokeEligibility} />
      <PamSessionCreateForm eligibilities={eligibilities} busy={busy} readOnly={readOnly} onRequest={requestElevation} />
      <PamHistoryDrawer selectedSessionId={historySessionId} entries={history} decision={decision} onCloseHistory={clearHistory} />
      <PamSessionsTable
        sessions={sessions}
        loading={loading}
        busy={busy}
        readOnly={readOnly}
        statusFilter={statusFilter}
        modeFilter={modeFilter}
        issuedStepUp={issuedStepUp}
        onStatusFilter={setStatusFilter}
        onModeFilter={setModeFilter}
        onDecide={decideApproval}
        onVerifyStepUp={verifyStepUpForSession}
        onActivate={activateSession}
        onRevoke={revokeSession}
        onReview={reviewEmergency}
        onEvaluate={evaluateSession}
        onHistory={inspectHistory}
      />
    </div>
  );
};
