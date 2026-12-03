import React, { useState } from 'react';
import { Download, RefreshCw, ShieldAlert } from 'lucide-react';
import { iamMatrixApi } from '../../api/iam-matrix.api';
import { useRolePermissionMatrix } from '../../hooks/useRolePermissionMatrix';
import { RolePermissionMatrixGrid } from '../../components/security/iam/RolePermissionMatrixGrid';

interface Props {
  activeRole: string;
}

export const RolePermissionMatrixSection: React.FC<Props> = ({ activeRole }) => {
  const {
    matrix,
    requests,
    roleComparison,
    impactPreview,
    proposals,
    domain,
    setDomain,
    search,
    setSearch,
    setPage,
    loading,
    submitting,
    error,
    message,
    refresh,
    toggleProposal,
    previewProposals,
    submitProposals,
    compareRoles,
    actOnRequest,
  } = useRolePermissionMatrix();

  const [justification, setJustification] = useState('');
  const [leftRole, setLeftRole] = useState('CORE_SYSTEM:SYSTEM_ADMIN');
  const [rightRole, setRightRole] = useState('CORE_SYSTEM:SECURITY_ADMIN');
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';

  const handleExport = async () => {
    const csv = await iamMatrixApi.exportCsv(domain || undefined);
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'role-permission-matrix.csv';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <section aria-labelledby="role-permission-matrix-heading" className="space-y-5 text-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="role-permission-matrix-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Enterprise Role-Permission Matrix
          </h1>
          <p className="mt-1 text-slate-500">
            Configured vs. effective authorization states, explicit-deny precedence, and governed bulk mapping requests
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => void handleExport()}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-2 font-semibold text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            <Download className="h-3.5 w-3.5" />
            Export CSV
          </button>
          <button
            type="button"
            onClick={() => void refresh()}
            disabled={loading}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-2 font-semibold text-slate-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>
      </div>

      {matrix && (
        <div className="flex items-center gap-2 rounded-xl border border-amber-200 bg-amber-50 px-4 py-2.5 text-amber-900 dark:border-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
          <ShieldAlert className="h-4 w-4 shrink-0" />
          <span>{matrix.configuredVsEffectiveNotice}</span>
        </div>
      )}

      {error && <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-rose-800">{error}</div>}
      {message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-emerald-800">{message}</div>}

      <div className="flex flex-wrap gap-2 rounded-2xl border border-slate-200 bg-white p-3 dark:border-slate-800 dark:bg-slate-900">
        <input
          type="search"
          value={search}
          onChange={(e) => {
            setPage(0);
            setSearch(e.target.value);
          }}
          placeholder="Search permission..."
          aria-label="Search matrix permissions"
          className="min-w-[200px] flex-1 rounded-xl border border-slate-200 px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800"
        />
        <select
          value={domain}
          onChange={(e) => {
            setPage(0);
            setDomain(e.target.value);
          }}
          aria-label="Filter matrix domain"
          className="rounded-xl border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
        >
          <option value="">All Domains</option>
          {['IAM', 'SUPPORT', 'INTEGRATION', 'REFERRAL', 'BILLING', 'VERIFICATION'].map((d) => (
            <option key={d} value={d}>
              {d}
            </option>
          ))}
        </select>
      </div>

      {matrix && (
        <RolePermissionMatrixGrid
          matrix={matrix}
          proposals={proposals}
          readOnly={readOnly}
          onToggleProposal={toggleProposal}
          onPageChange={setPage}
        />
      )}

      {!readOnly && proposals.length > 0 && (
        <div className="rounded-2xl border border-blue-200 bg-blue-50/70 p-4 space-y-3 dark:border-blue-900 dark:bg-blue-950/20">
          <div className="font-semibold text-blue-900 dark:text-blue-200">
            Governed Bulk Mapping Proposal ({proposals.length} change(s) staged)
          </div>
          <div className="flex flex-wrap gap-2">
            <input
              value={justification}
              onChange={(e) => setJustification(e.target.value)}
              placeholder="Governance justification..."
              className="min-w-[240px] flex-1 rounded-lg border border-blue-200 bg-white px-3 py-1.5 dark:border-blue-800 dark:bg-slate-900"
            />
            <button
              type="button"
              onClick={() => void previewProposals(justification)}
              className="rounded-lg border border-blue-300 bg-white px-3 py-1.5 font-semibold text-blue-800"
            >
              Preview Impact
            </button>
            <button
              type="button"
              disabled={submitting || !justification.trim()}
              onClick={() => void submitProposals(justification)}
              className="rounded-lg bg-blue-600 px-3 py-1.5 font-semibold text-white disabled:opacity-50"
            >
              Submit Bulk Request
            </button>
          </div>
          {impactPreview && (
            <div className="rounded-lg bg-white p-3 dark:bg-slate-900">
              <div>
                Total changes: {impactPreview.totalChanges} · Protected blockers: {impactPreview.blockedProtectedCount}
              </div>
              {impactPreview.blockers.map((b) => (
                <div key={b} className="text-rose-600">{b}</div>
              ))}
            </div>
          )}
        </div>
      )}

      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="text-sm font-semibold">Role-to-Role Comparison</h2>
          <div className="flex flex-wrap gap-2">
            <input value={leftRole} onChange={(e) => setLeftRole(e.target.value)} className="flex-1 rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            <input value={rightRole} onChange={(e) => setRightRole(e.target.value)} className="flex-1 rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            <button type="button" onClick={() => void compareRoles(leftRole, rightRole)} className="rounded-lg bg-slate-900 px-3 py-1.5 font-semibold text-white dark:bg-blue-600">
              Compare
            </button>
          </div>
          {roleComparison && (
            <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
              Shared: {roleComparison.shared.length} · Only left: {roleComparison.onlyLeft.length} · Only right:{' '}
              {roleComparison.onlyRight.length} · Explicit denies: {roleComparison.explicitDenies.length}
            </div>
          )}
        </div>

        <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="text-sm font-semibold">Matrix Governance Queue</h2>
          {!requests || requests.content.length === 0 ? (
            <p className="text-slate-500">No pending matrix change requests.</p>
          ) : (
            <ul className="divide-y divide-slate-100 dark:divide-slate-800">
              {requests.content.slice(0, 6).map((r) => (
                <li key={r.id} className="flex items-center justify-between gap-2 py-2">
                  <div>
                    <div className="font-mono font-semibold">{r.requestCode}</div>
                    <div className="text-[11px] text-slate-500">
                      {r.requestKind} · {r.requestedState}/{r.approvedState}/{r.publishedState}/{r.effectiveState}
                    </div>
                  </div>
                  {!readOnly && r.status === 'PENDING_APPROVAL' && (
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() =>
                        void actOnRequest(
                          () =>
                            iamMatrixApi.decideRequest(r.id, {
                              expectedVersion: r.version,
                              approve: true,
                              reason: 'Approved in matrix governance queue',
                              correlationId: `m52-dec-${r.id}`,
                            }),
                          `Approved ${r.requestCode}`,
                        )
                      }
                      className="rounded bg-emerald-600 px-2 py-1 text-[11px] font-semibold text-white"
                    >
                      Approve
                    </button>
                  )}
                  {!readOnly && r.status === 'APPROVED' && (
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() =>
                        void actOnRequest(
                          () =>
                            iamMatrixApi.publishRequest(r.id, {
                              expectedVersion: r.version,
                              reason: 'Attempt publish',
                              correlationId: `m52-pub-${r.id}`,
                            }),
                          `Published ${r.requestCode}`,
                        )
                      }
                      className="rounded bg-slate-900 px-2 py-1 text-[11px] font-semibold text-white dark:bg-blue-600"
                    >
                      Publish
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </section>
  );
};
