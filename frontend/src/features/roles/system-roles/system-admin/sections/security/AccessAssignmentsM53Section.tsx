import React, { useState } from 'react';
import { RefreshCw, ShieldAlert } from 'lucide-react';
import { iamExplorerApi } from '../../api/iam-explorer.api';
import { useAccessAssignments } from '../../hooks/useAccessAssignments';
import type { AssignmentRequestKind } from '../../types/iam-explorer.types';

interface Props {
  activeRole: string;
}

export const AccessAssignmentsM53Section: React.FC<Props> = ({ activeRole }) => {
  const { requests, impact, loading, submitting, error, message, refresh, preview, runAction } = useAccessAssignments();
  const [targetPrincipalId, setTargetPrincipalId] = useState('2');
  const [scopeType, setScopeType] = useState('PLATFORM');
  const [requestKind, setRequestKind] = useState<AssignmentRequestKind>('ROLE_ASSIGNMENT');
  const [targetRoleOrPermission, setTargetRoleOrPermission] = useState('');
  const [justification, setJustification] = useState('');
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';

  return (
    <section aria-labelledby="access-assignments-m53-heading" className="space-y-5 text-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="access-assignments-m53-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Governed Access Assignment Workspace
          </h1>
          <p className="mt-1 text-slate-500">
            Governed role/permission assignments, SoD &amp; grant-boundary validation, and approval workflow (Module 53)
          </p>
        </div>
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

      {readOnly && (
        <div className="flex items-center gap-2 rounded-xl border border-blue-200 bg-blue-50 px-4 py-2 text-blue-900">
          <ShieldAlert className="h-4 w-4" />
          Read-only visibility active for {activeRole}.
        </div>
      )}

      {error && <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-rose-800">{error}</div>}
      {message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-emerald-800">{message}</div>}

      {!readOnly && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            void runAction(
              () =>
                iamExplorerApi.submitAssignmentRequest({
                  targetPrincipalId: Number(targetPrincipalId),
                  scopeType,
                  requestKind,
                  targetRoleOrPermission,
                  justification,
                  correlationId: `m53-req-${Date.now()}`,
                }),
              'Submitted governed access assignment request',
            );
          }}
          className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 dark:border-slate-800 dark:bg-slate-900"
        >
          <h2 className="text-sm font-semibold">Submit Governed Assignment Request</h2>
          <div className="grid gap-2 sm:grid-cols-4">
            <input
              type="number"
              required
              value={targetPrincipalId}
              onChange={(e) => setTargetPrincipalId(e.target.value)}
              placeholder="Principal ID"
              className="rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
            />
            <select value={scopeType} onChange={(e) => setScopeType(e.target.value)} className="rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800">
              <option value="PLATFORM">PLATFORM</option>
              <option value="COMPANY">COMPANY</option>
            </select>
            <select
              value={requestKind}
              onChange={(e) => setRequestKind(e.target.value as AssignmentRequestKind)}
              className="rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
            >
              {['ROLE_ASSIGNMENT', 'PERMISSION_GRANT', 'RENEWAL', 'REVOCATION'].map((k) => (
                <option key={k} value={k}>
                  {k}
                </option>
              ))}
            </select>
            <input
              required
              value={targetRoleOrPermission}
              onChange={(e) => setTargetRoleOrPermission(e.target.value)}
              placeholder="Role or permission key"
              className="rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
            />
          </div>
          <div className="flex flex-wrap gap-2">
            <input
              required
              value={justification}
              onChange={(e) => setJustification(e.target.value)}
              placeholder="Justification..."
              className="min-w-[240px] flex-1 rounded-lg border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
            />
            <button
              type="button"
              onClick={() =>
                void preview({
                  targetPrincipalId: Number(targetPrincipalId),
                  scopeType,
                  requestKind,
                  targetRoleOrPermission,
                  justification: justification || 'Preview',
                })
              }
              className="rounded-lg border border-slate-200 px-3 py-1.5 font-semibold"
            >
              Preview Impact
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-lg bg-blue-600 px-3 py-1.5 font-semibold text-white disabled:opacity-50"
            >
              Submit Request
            </button>
          </div>
          {impact && (
            <div className="rounded-xl bg-amber-50 p-3 text-amber-900">
              Grant boundary: {impact.grantBoundaryStatus} · Blockers: {impact.blockers.join(' | ')}
            </div>
          )}
        </form>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 overflow-x-auto">
        <h2 className="mb-3 text-sm font-semibold">
          Assignment Governance Queue (Requested · Approved · Provisioning · Effective)
        </h2>
        <table className="w-full text-left">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
              <th className="py-2 pr-3">Request</th>
              <th className="py-2 pr-3">Principal / Target</th>
              <th className="py-2 pr-3">Requested</th>
              <th className="py-2 pr-3">Approved</th>
              <th className="py-2 pr-3">Provisioning</th>
              <th className="py-2 pr-3">Effective</th>
              <th className="py-2 text-right">Actions</th>
            </tr>
          </thead>
          <tbody>
            {!requests || requests.content.length === 0 ? (
              <tr>
                <td colSpan={7} className="py-5 text-center text-slate-500">
                  No assignment governance requests recorded.
                </td>
              </tr>
            ) : (
              requests.content.map((r) => (
                <tr key={r.id} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                  <td className="py-2 pr-3 font-mono font-semibold">{r.requestCode}</td>
                  <td className="py-2 pr-3">
                    #{r.targetPrincipalId} · {r.targetRoleOrPermission}
                  </td>
                  <td className="py-2 pr-3">{r.requestedState}</td>
                  <td className="py-2 pr-3">{r.approvedState}</td>
                  <td className="py-2 pr-3">{r.provisioningState}</td>
                  <td className="py-2 pr-3">{r.effectiveState}</td>
                  <td className="py-2 text-right">
                    {!readOnly && r.status === 'PENDING_APPROVAL' && (
                      <button
                        type="button"
                        disabled={submitting}
                        onClick={() =>
                          void runAction(
                            () =>
                              iamExplorerApi.decideAssignmentRequest(r.id, {
                                expectedVersion: r.version,
                                approve: true,
                                reason: 'Independent approval',
                                correlationId: `m53-app-${r.id}`,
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
                          void runAction(
                            () =>
                              iamExplorerApi.executeAssignmentRequest(r.id, {
                                expectedVersion: r.version,
                                reason: 'Attempt provisioning',
                                correlationId: `m53-exec-${r.id}`,
                              }),
                            `Provisioned ${r.requestCode}`,
                          )
                        }
                        className="rounded bg-slate-900 px-2 py-1 text-[11px] font-semibold text-white dark:bg-blue-600"
                      >
                        Provision
                      </button>
                    )}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </section>
  );
};
