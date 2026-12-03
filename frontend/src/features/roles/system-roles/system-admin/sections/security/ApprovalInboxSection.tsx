import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckSquare, RefreshCw, ShieldAlert } from 'lucide-react';
import { iamGovernanceApi } from '../../api/iam-governance.api';
import { useGovernanceHub } from '../../hooks/useGovernanceHub';

interface Props {
  activeRole: string;
}

export const ApprovalInboxSection: React.FC<Props> = ({ activeRole }) => {
  const {
    dashboard,
    inbox,
    myRequests,
    bulkResult,
    setBulkResult,
    loading,
    submitting,
    error,
    message,
    refresh,
    runAction,
  } = useGovernanceHub();

  const [selected, setSelected] = useState<Record<string, boolean>>({});
  const [bulkReason, setBulkReason] = useState('');
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';

  const keyFor = (m: string, id: number) => `${m}:${id}`;
  const selectedItems = inbox
    .filter((item) => selected[keyFor(item.sourceModule, item.requestId)])
    .map((item) => ({
      sourceModule: item.sourceModule,
      requestId: item.requestId,
      expectedVersion: item.version,
    }));

  return (
    <section aria-labelledby="approval-inbox-heading" className="space-y-5 text-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="approval-inbox-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Enterprise Governance &amp; Approval Inbox
          </h1>
          <p className="mt-1 text-slate-500">
            Unified approval queue across Modules 51–55, personal access requests, PAM, and certification links (Module 55)
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link to="/system-admin/security/privileged-access" className="rounded-xl border border-slate-200 bg-white px-3 py-2 font-semibold dark:border-slate-700 dark:bg-slate-900">
            PAM Workspace
          </Link>
          <Link to="/system-admin/security/access-certification" className="rounded-xl border border-slate-200 bg-white px-3 py-2 font-semibold dark:border-slate-700 dark:bg-slate-900">
            Certification Workspace
          </Link>
          <button
            type="button"
            onClick={() => void refresh()}
            disabled={loading}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 font-semibold dark:border-slate-700 dark:bg-slate-900"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>
      </div>

      {readOnly && (
        <div className="flex items-center gap-2 rounded-xl border border-blue-200 bg-blue-50 px-4 py-2 text-blue-900">
          <ShieldAlert className="h-4 w-4" />
          Read-only governance oversight active for {activeRole}.
        </div>
      )}

      {error && <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-rose-800">{error}</div>}
      {message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-emerald-800">{message}</div>}

      {dashboard && (
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-slate-500">Unified Pending Approvals</span>
            <p className="mt-1 text-2xl font-bold">{dashboard.unifiedPendingApprovals}</p>
            <p className="text-slate-500">My pending requests: {dashboard.myPendingAccessRequests}</p>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-slate-500">PAM &amp; Temporal Access</span>
            <p className="mt-1 text-2xl font-bold">
              {dashboard.activePamSessions} / {dashboard.activeTemporalGrants}
            </p>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-slate-500">Certifications &amp; Remediations</span>
            <p className="mt-1 text-2xl font-bold">
              {dashboard.activeCertificationCampaigns} / {dashboard.openRemediationCases}
            </p>
          </div>
          <div className="rounded-2xl border border-amber-200 bg-amber-50/70 p-4 dark:border-amber-900 dark:bg-amber-950/20">
            <span className="font-semibold text-amber-900 dark:text-amber-200">Phase 11 Readiness Gate</span>
            <p className="mt-1 font-bold">
              Impl: {dashboard.phase11ImplementationReadiness} · Prod: {dashboard.phase11ProductionReadiness}
            </p>
          </div>
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="inline-flex items-center gap-1.5 text-sm font-semibold">
            <CheckSquare className="h-4 w-4 text-blue-600" />
            Unified Governance Approval Inbox ({inbox.length})
          </h2>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
                <th className="py-2 pr-2">Select</th>
                <th className="py-2 pr-3">Module / Code</th>
                <th className="py-2 pr-3">Kind</th>
                <th className="py-2 pr-3">Target Summary</th>
                <th className="py-2">Status</th>
              </tr>
            </thead>
            <tbody>
              {inbox.length === 0 ? (
                <tr>
                  <td colSpan={5} className="py-5 text-center text-slate-500">
                    No pending approvals in the unified inbox.
                  </td>
                </tr>
              ) : (
                inbox.map((item) => {
                  const k = keyFor(item.sourceModule, item.requestId);
                  return (
                    <tr key={k} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                      <td className="py-2 pr-2">
                        <input
                          type="checkbox"
                          disabled={readOnly}
                          checked={!!selected[k]}
                          onChange={(e) => setSelected((prev) => ({ ...prev, [k]: e.target.checked }))}
                        />
                      </td>
                      <td className="py-2 pr-3 font-mono font-semibold">
                        {item.sourceModule} · {item.requestCode}
                      </td>
                      <td className="py-2 pr-3">{item.kind}</td>
                      <td className="py-2 pr-3">{item.targetSummary}</td>
                      <td className="py-2">{item.status}</td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        {!readOnly && selectedItems.length > 0 && (
          <div className="flex flex-wrap gap-2 rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
            <input
              value={bulkReason}
              onChange={(e) => setBulkReason(e.target.value)}
              placeholder="Independent decision reason..."
              className="min-w-[220px] flex-1 rounded-lg border border-slate-200 bg-white px-3 py-1.5 dark:border-slate-700 dark:bg-slate-900"
            />
            <button
              type="button"
              disabled={submitting || !bulkReason.trim()}
              onClick={() =>
                void runAction(
                  () =>
                    iamGovernanceApi
                      .bulkDecide({
                        items: selectedItems,
                        approve: true,
                        reason: bulkReason,
                        correlationId: `m55-bulk-${Date.now()}`,
                      })
                      .then(setBulkResult),
                  `Processed ${selectedItems.length} approval decision(s)`,
                )
              }
              className="rounded-lg bg-emerald-600 px-3 py-1.5 font-semibold text-white disabled:opacity-50"
            >
              Approve Selected ({selectedItems.length})
            </button>
          </div>
        )}
        {bulkResult && (
          <div className="rounded-xl bg-slate-50 p-3 text-[11px] dark:bg-slate-800/60">
            Succeeded: {bulkResult.succeeded} · Failed: {bulkResult.failed} · {bulkResult.results.join(' | ')}
          </div>
        )}
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="mb-2 text-sm font-semibold">Personal Access Requests</h2>
        {!myRequests || myRequests.content.length === 0 ? (
          <p className="text-slate-500">No personal access requests found.</p>
        ) : (
          <ul className="divide-y divide-slate-100 dark:divide-slate-800">
            {myRequests.content.map((r) => (
              <li key={r.id} className="flex justify-between py-2">
                <span className="font-mono font-semibold">
                  {r.requestCode} ({r.scopeType})
                </span>
                <span>{r.status}</span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
};
