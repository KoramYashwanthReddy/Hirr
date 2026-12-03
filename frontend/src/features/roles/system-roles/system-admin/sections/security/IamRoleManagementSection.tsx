import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { Plus, RefreshCw, ShieldAlert } from 'lucide-react';
import { iamAdminApi } from '../../api/iam-admin.api';
import { useIamRoleManagement } from '../../hooks/useIamRoleManagement';
import { IamRoleDirectoryTable } from '../../components/security/iam/IamRoleDirectoryTable';
import { IamRoleDetailPanel } from '../../components/security/iam/IamRoleDetailPanel';
import { IamRoleGovernanceModals, type ModalMode } from '../../components/security/iam/IamRoleGovernanceModals';

interface Props {
  activeRole: string;
}

export const IamRoleManagementSection: React.FC<Props> = ({ activeRole }) => {
  const {
    roles,
    requests,
    capabilities,
    selectedDetail,
    identities,
    comparison,
    search,
    setSearch,
    scopeType,
    setScopeType,
    classification,
    setClassification,
    lifecycle,
    setLifecycle,
    protectedOnly,
    setProtectedOnly,
    sortBy,
    setSortBy,
    sortDir,
    setSortDir,
    page,
    setPage,
    loading,
    submitting,
    error,
    actionMessage,
    refresh,
    selectRole,
    compareRoleVersions,
    runAction,
    setSelectedDetail,
  } = useIamRoleManagement();

  const [modalMode, setModalMode] = useState<ModalMode>(null);
  const readOnly = capabilities?.readOnly ?? (activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN');

  const dashboardPath =
    activeRole === 'SECURITY_ADMIN'
      ? '/security-admin/iam-command-center'
      : activeRole === 'AUDIT_ADMIN'
        ? '/audit-admin/iam-command-center'
        : activeRole === 'COMPLIANCE_ADMIN'
          ? '/compliance-admin/iam-command-center'
          : activeRole === 'SUPER_ADMIN'
            ? '/super-admin/iam-command-center'
            : '/system-admin/security/iam-command-center';

  return (
    <section aria-labelledby="iam-role-management-heading" className="space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1
            id="iam-role-management-heading"
            className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900 dark:text-white"
          >
            System Role Management Workspace
          </h1>
          <p className="mt-1 text-xs text-slate-500">
            Canonical role inventory, dependency &amp; impact analysis, governed change requests, and version history
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Link
            to={dashboardPath}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            IAM Command Center
          </Link>
          {!readOnly && (
            <button
              type="button"
              onClick={() => setModalMode('create')}
              className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-blue-700"
            >
              <Plus className="h-3.5 w-3.5" />
              Request New Role
            </button>
          )}
          <button
            type="button"
            onClick={() => void refresh()}
            disabled={loading}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>
      </div>

      {readOnly && (
        <div className="flex items-center gap-2 rounded-xl border border-blue-200 bg-blue-50 px-4 py-2.5 text-xs text-blue-900 dark:border-blue-900 dark:bg-blue-950/30 dark:text-blue-200">
          <ShieldAlert className="h-4 w-4 shrink-0" aria-hidden="true" />
          <span>Read-only audit/compliance visibility active. Role mutation requests are disabled.</span>
        </div>
      )}

      {error && (
        <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-xs text-rose-800 dark:border-rose-900 dark:bg-rose-950/30 dark:text-rose-200">
          {error}
        </div>
      )}
      {actionMessage && (
        <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/30 dark:text-emerald-200">
          {actionMessage}
        </div>
      )}

      <IamRoleDirectoryTable
        roles={roles}
        search={search}
        onSearchChange={(v) => {
          setPage(0);
          setSearch(v);
        }}
        scopeType={scopeType}
        onScopeChange={(v) => {
          setPage(0);
          setScopeType(v);
        }}
        classification={classification}
        onClassificationChange={(v) => {
          setPage(0);
          setClassification(v);
        }}
        lifecycle={lifecycle}
        onLifecycleChange={(v) => {
          setPage(0);
          setLifecycle(v);
        }}
        protectedOnly={protectedOnly}
        onProtectedOnlyChange={(v) => {
          setPage(0);
          setProtectedOnly(v);
        }}
        sortBy={sortBy}
        onSortByChange={setSortBy}
        sortDir={sortDir}
        onSortDirToggle={() => setSortDir((d) => (d === 'asc' ? 'desc' : 'asc'))}
        page={page}
        onPageChange={setPage}
        onSelectRole={(id) => void selectRole(id)}
      />

      {selectedDetail && (
        <IamRoleDetailPanel
          detail={selectedDetail}
          identities={identities}
          comparison={comparison}
          readOnly={readOnly}
          onClose={() => setSelectedDetail(null)}
          onCompare={(roleId, baseRev, targetRev) => void compareRoleVersions(roleId, baseRev, targetRev)}
          onOpenClone={() => setModalMode('clone')}
          onOpenEdit={() => setModalMode('metadata')}
          onOpenLifecycle={() => setModalMode('lifecycle')}
        />
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-sm font-semibold text-slate-900 dark:text-white">
          Governance Approval Queue (Requested · Approved · Published · Effective)
        </h2>
        <div className="mt-3 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
                <th className="py-2 pr-3">Request</th>
                <th className="py-2 pr-3">Target Role</th>
                <th className="py-2 pr-3">Requested</th>
                <th className="py-2 pr-3">Approved</th>
                <th className="py-2 pr-3">Published</th>
                <th className="py-2 pr-3">Effective</th>
                <th className="py-2 text-right">Actions</th>
              </tr>
            </thead>
            <tbody>
              {!requests || requests.content.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-5 text-center text-slate-500">
                    No role governance requests submitted yet.
                  </td>
                </tr>
              ) : (
                requests.content.map((req) => (
                  <tr key={req.id} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                    <td className="py-2 pr-3 font-mono font-semibold">{req.requestCode}</td>
                    <td className="py-2 pr-3">
                      <div>
                        {req.namespace}:{req.roleCode} ({req.requestType})
                      </div>
                      {req.executionBlockerReason && (
                        <div className="text-[11px] text-rose-600">{req.executionBlockerReason}</div>
                      )}
                    </td>
                    <td className="py-2 pr-3">{req.requestedState}</td>
                    <td className="py-2 pr-3">{req.approvedState}</td>
                    <td className="py-2 pr-3">{req.publishedState}</td>
                    <td className="py-2 pr-3">{req.effectiveState}</td>
                    <td className="py-2 text-right">
                      {!readOnly && req.status === 'PENDING_APPROVAL' && (
                        <div className="inline-flex gap-1.5">
                          <button
                            type="button"
                            disabled={submitting}
                            onClick={() =>
                              void runAction(
                                () =>
                                  iamAdminApi.decideRequest(req.id, {
                                    expectedVersion: req.version,
                                    approve: true,
                                    reason: 'Independent governance approval',
                                    correlationId: `m51-app-${req.id}`,
                                  }),
                                `Approved request ${req.requestCode}`,
                              )
                            }
                            className="rounded bg-emerald-600 px-2 py-1 text-[11px] font-semibold text-white"
                          >
                            Approve
                          </button>
                          <button
                            type="button"
                            disabled={submitting}
                            onClick={() =>
                              void runAction(
                                () =>
                                  iamAdminApi.decideRequest(req.id, {
                                    expectedVersion: req.version,
                                    approve: false,
                                    reason: 'Rejected by governance reviewer',
                                    correlationId: `m51-rej-${req.id}`,
                                  }),
                                `Rejected request ${req.requestCode}`,
                              )
                            }
                            className="rounded bg-rose-600 px-2 py-1 text-[11px] font-semibold text-white"
                          >
                            Reject
                          </button>
                        </div>
                      )}
                      {!readOnly && req.status === 'APPROVED' && (
                        <button
                          type="button"
                          disabled={submitting}
                          onClick={() =>
                            void runAction(
                              () =>
                                iamAdminApi.publishRequest(req.id, {
                                  expectedVersion: req.version,
                                  reason: 'Publish approved role change',
                                  correlationId: `m51-pub-${req.id}`,
                                }),
                              `Publish executed for ${req.requestCode}`,
                            )
                          }
                          className="rounded bg-slate-900 px-2 py-1 text-[11px] font-semibold text-white dark:bg-blue-600"
                        >
                          Publish
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      <IamRoleGovernanceModals
        mode={modalMode}
        targetRole={selectedDetail?.summary ?? null}
        submitting={submitting}
        onClose={() => setModalMode(null)}
        onSubmitCreate={(payload) => {
          setModalMode(null);
          void runAction(() => iamAdminApi.submitCreateRequest(payload), 'Role creation request submitted');
        }}
        onSubmitClone={(roleId, payload) => {
          setModalMode(null);
          void runAction(() => iamAdminApi.submitCloneRequest(roleId, payload), 'Role clone request submitted');
        }}
        onSubmitMetadata={(roleId, payload) => {
          setModalMode(null);
          void runAction(() => iamAdminApi.submitMetadataRequest(roleId, payload), 'Metadata update request submitted');
        }}
        onSubmitLifecycle={(roleId, payload) => {
          setModalMode(null);
          void runAction(() => iamAdminApi.submitLifecycleRequest(roleId, payload), 'Lifecycle change request submitted');
        }}
      />
    </section>
  );
};
