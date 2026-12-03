import React, { useState } from 'react';
import { Building2, RefreshCw, ShieldAlert } from 'lucide-react';
import { iamCompanyApi } from '../api/iam-company.api';
import { useCompanyGovernance } from '../hooks/useCompanyGovernance';

interface Props {
  activeRole: string;
}

export const CompanyAccessGovernanceSection: React.FC<Props> = ({ activeRole }) => {
  const {
    companies,
    tenantId,
    setTenantId,
    dashboard,
    members,
    requests,
    search,
    setSearch,
    loading,
    submitting,
    error,
    message,
    refresh,
    runAction,
  } = useCompanyGovernance();

  const [proposedOwnerId, setProposedOwnerId] = useState('');
  const [ownerJust, setOwnerJust] = useState('');
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';
  const isOwner = activeRole === 'COMPANY_OWNER' || activeRole === 'SUPER_ADMIN' || activeRole === 'SYSTEM_ADMIN';

  return (
    <section aria-labelledby="company-governance-heading" className="space-y-5 text-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="company-governance-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Company Access Administration
          </h1>
          <p className="mt-1 text-slate-500">
            Tenant-isolated membership directory, lifecycle governance, ownership transfers, and approval queue (Module 54)
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {companies.length > 0 && (
            <select
              value={tenantId}
              onChange={(e) => setTenantId(Number(e.target.value))}
              aria-label="Switch authorized company"
              className="rounded-xl border border-slate-200 bg-white px-3 py-2 font-semibold dark:border-slate-700 dark:bg-slate-900"
            >
              {companies.map((c) => (
                <option key={c.tenantId} value={c.tenantId}>
                  {c.companyName} ({c.memberRole})
                </option>
              ))}
            </select>
          )}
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
          Read-only visibility active for {activeRole}.
        </div>
      )}

      {error && <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-rose-800">{error}</div>}
      {message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-emerald-800">{message}</div>}

      {dashboard && (
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <div className="flex items-center justify-between text-slate-500">
              <span>{dashboard.companyName}</span>
              <Building2 className="h-4 w-4 text-blue-600" />
            </div>
            <p className="mt-2 text-2xl font-bold">{dashboard.totalMembers} members</p>
            <p className="mt-1 text-slate-500">
              {dashboard.activeMembers} active · {dashboard.suspendedMembers} suspended
            </p>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-slate-500">Custom Roles &amp; Org Units</span>
            <p className="mt-2 text-2xl font-bold">
              {dashboard.customRolesCount} / {dashboard.orgUnitsCount}
            </p>
            <p className="mt-1 text-slate-500">Pending invites: {dashboard.pendingInvitations}</p>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-slate-500">Pending Approvals &amp; Risks</span>
            <p className="mt-2 text-2xl font-bold">
              {dashboard.pendingGovernanceRequests} / {dashboard.openRisksCount}
            </p>
          </div>
          <div className="rounded-2xl border border-amber-200 bg-amber-50/70 p-4 dark:border-amber-900 dark:bg-amber-950/20">
            <span className="font-semibold text-amber-900 dark:text-amber-200">Permission Ceiling</span>
            <p className="mt-1 text-[11px] text-amber-800 dark:text-amber-300">
              {dashboard.permissionCeilingNotes[0]}
            </p>
          </div>
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-sm font-semibold">Company Membership Directory</h2>
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search member..."
            className="rounded-xl border border-slate-200 px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800"
          />
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
                <th className="py-2 pr-3">Member</th>
                <th className="py-2 pr-3">Role</th>
                <th className="py-2 pr-3">Status</th>
                <th className="py-2 text-right">Governance</th>
              </tr>
            </thead>
            <tbody>
              {!members || members.content.length === 0 ? (
                <tr>
                  <td colSpan={4} className="py-5 text-center text-slate-500">
                    No members found in this company tenant.
                  </td>
                </tr>
              ) : (
                members.content.map((m) => (
                  <tr key={m.memberId} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                    <td className="py-2 pr-3">
                      <div className="font-semibold">{m.displayName}</div>
                      <div className="text-[11px] text-slate-500">{m.maskedEmail}</div>
                    </td>
                    <td className="py-2 pr-3">{m.companyRole}</td>
                    <td className="py-2 pr-3">{m.status}</td>
                    <td className="py-2 text-right">
                      {!readOnly && m.principalId && (
                        <button
                          type="button"
                          disabled={submitting}
                          onClick={() =>
                            void runAction(
                              () =>
                                iamCompanyApi.submitMembershipLifecycleRequest(tenantId, {
                                  targetPrincipalId: m.principalId,
                                  requestKind: 'MEMBERSHIP_SUSPEND',
                                  justification: 'Requested from company directory',
                                  correlationId: `m54-susp-${m.principalId}`,
                                }),
                              `Submitted suspension request for member #${m.principalId}`,
                            )
                          }
                          className="rounded border border-slate-200 px-2 py-1 text-[11px] font-semibold hover:bg-slate-50 dark:border-slate-700"
                        >
                          Request Suspend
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

      {!readOnly && isOwner && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            void runAction(
              () =>
                iamCompanyApi.submitOwnershipTransferRequest(tenantId, {
                  proposedOwnerPrincipalId: Number(proposedOwnerId),
                  justification: ownerJust,
                  correlationId: `m54-own-${Date.now()}`,
                }),
              'Submitted company ownership transfer request',
            );
          }}
          className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2.5 dark:border-slate-800 dark:bg-slate-900"
        >
          <h2 className="text-sm font-semibold">Governed Ownership Transfer Request</h2>
          <div className="flex flex-wrap gap-2">
            <input
              type="number"
              required
              value={proposedOwnerId}
              onChange={(e) => setProposedOwnerId(e.target.value)}
              placeholder="Proposed owner principal ID"
              className="w-52 rounded-lg border border-slate-200 px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800"
            />
            <input
              required
              value={ownerJust}
              onChange={(e) => setOwnerJust(e.target.value)}
              placeholder="Justification..."
              className="min-w-[220px] flex-1 rounded-lg border border-slate-200 px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800"
            />
            <button type="submit" disabled={submitting} className="rounded-lg bg-slate-900 px-3 py-1.5 font-semibold text-white dark:bg-blue-600">
              Request Transfer
            </button>
          </div>
        </form>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="mb-2 text-sm font-semibold">Company Governance Requests</h2>
        {!requests || requests.content.length === 0 ? (
          <p className="text-slate-500">No pending or historical company governance requests.</p>
        ) : (
          <ul className="divide-y divide-slate-100 dark:divide-slate-800">
            {requests.content.map((r) => (
              <li key={r.id} className="flex items-center justify-between gap-2 py-2">
                <div>
                  <span className="font-mono font-semibold">{r.requestCode}</span> · {r.requestKind} · {r.targetIdentifier}
                  <div className="text-[11px] text-slate-500">
                    {r.requestedState} / {r.approvedState} / {r.executionState} / {r.effectiveState}
                  </div>
                </div>
                <div className="flex gap-1.5">
                  {!readOnly && r.status === 'PENDING_APPROVAL' && (
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() =>
                        void runAction(
                          () =>
                            iamCompanyApi.decideRequest(tenantId, r.id, {
                              expectedVersion: r.version,
                              approve: true,
                              reason: 'Approved by independent reviewer',
                              correlationId: `m54-app-${r.id}`,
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
                            iamCompanyApi.executeRequest(tenantId, r.id, {
                              expectedVersion: r.version,
                              reason: 'Execute approved request',
                              correlationId: `m54-exec-${r.id}`,
                            }),
                          `Executed ${r.requestCode}`,
                        )
                      }
                      className="rounded bg-slate-900 px-2 py-1 text-[11px] font-semibold text-white dark:bg-blue-600"
                    >
                      Execute
                    </button>
                  )}
                </div>
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
};
