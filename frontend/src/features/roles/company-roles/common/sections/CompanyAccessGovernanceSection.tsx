import React, { useState } from 'react';
import { RefreshCw, Search, ShieldAlert } from 'lucide-react';
import { iamCompanyApi } from '../api/iam-company.api';
import { useCompanyGovernance } from '../hooks/useCompanyGovernance';
import { companyRoleStyles } from '../styles/company-roles.styles';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../components';
import { CompanyGovernanceRequestsPanel } from '../components/governance/CompanyGovernanceRequestsPanel';
import { CompanyMemberItem } from '../types/iam-company.types';

export const CompanyAccessGovernanceSection: React.FC<{ activeRole: string }> = ({ activeRole }) => {
  const gov = useCompanyGovernance();
  const [proposedOwnerId, setProposedOwnerId] = useState('');
  const [ownerJust, setOwnerJust] = useState('');
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN' || Boolean(gov.dashboard?.readOnlyActor);
  const isOwner = activeRole === 'COMPANY_OWNER' || activeRole === 'SUPER_ADMIN' || activeRole === 'SYSTEM_ADMIN';

  if (gov.resolvingTenant || (gov.loading && !gov.dashboard)) {
    return <CompanyStateBanner variant="loading" title="Loading Access Governance" />;
  }
  if (!gov.tenantId) {
    return <CompanyStateBanner variant="empty" title="No Authorized Company" message="No active company tenant was found for your session." />;
  }
  if (gov.error && !gov.dashboard) {
    return <CompanyStateBanner variant="error" title="Unable to load access governance" message={gov.error} onRetry={gov.refresh} />;
  }

  const d = gov.dashboard;
  const kpis = d ? [
    { label: 'Active Members', value: `${d.activeMembers} / ${d.totalMembers}`, tone: 'blue' as const },
    { label: 'Suspended / Invites', value: `${d.suspendedMembers} / ${d.pendingInvitations}`, tone: 'amber' as const },
    { label: 'Custom Roles / Units', value: `${d.customRolesCount} / ${d.orgUnitsCount}`, tone: 'green' as const },
    { label: 'Pending / Open Risks', value: `${d.pendingGovernanceRequests} / ${d.openRisksCount}`, tone: 'default' as const },
  ] : [];

  const transferCandidates = (gov.members?.content || []).filter((m) => m.status === 'ACTIVE' && m.companyRole !== 'COMPANY_OWNER');

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="font-display text-lg font-semibold tracking-tight">Access Governance &amp; Dual-Control</h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">
            Tenant-isolated membership lifecycle, ownership transfers, and approval workflows.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {gov.companies.length > 0 && (
            <select value={gov.tenantId} onChange={(e) => gov.setTenantId(Number(e.target.value))} aria-label="Switch authorized company" className={`${companyRoleStyles.input} !w-auto`}>
              {gov.companies.map((c) => <option key={c.tenantId} value={c.tenantId}>{c.companyName} ({c.memberRole})</option>)}
            </select>
          )}
          <button type="button" onClick={() => void gov.refresh()} disabled={gov.loading} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className={`w-4 h-4 ${gov.loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
        </div>
      </div>

      {readOnly && (
        <div className="flex items-center gap-2 rounded-xl border border-blue-200 bg-blue-50 px-4 py-2.5 text-xs text-blue-900 dark:bg-blue-950/30 dark:border-blue-900 dark:text-blue-200">
          <ShieldAlert className="h-4 w-4 shrink-0" /> Read-only visibility active for {activeRole}.
        </div>
      )}
      {gov.error && <CompanyStateBanner variant="error" title="Operation failed" message={gov.error} />}
      {gov.message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs text-emerald-800">{gov.message}</div>}

      <CompanyStatGrid items={kpis} />

      {d?.permissionCeilingNotes?.[0] && (
        <div className="rounded-xl border border-amber-200 bg-amber-50/70 px-4 py-3 text-xs text-amber-900 dark:border-amber-900 dark:bg-amber-950/20 dark:text-amber-200">
          <strong className="font-semibold">Permission Ceiling Policy:</strong> {d.permissionCeilingNotes[0]}
        </div>
      )}

      <section aria-labelledby="gov-members-heading" className="space-y-3">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <h2 id="gov-members-heading" className={companyRoleStyles.sectionTitle}>Company Membership Directory</h2>
          <div className="relative w-full sm:w-72">
            <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-2.5" />
            <input type="search" value={gov.search} onChange={(e) => gov.setSearch(e.target.value)} placeholder="Search member..." aria-label="Search members" className={`${companyRoleStyles.input} pl-9`} />
          </div>
        </div>
        <CompanyDataTable<CompanyMemberItem>
          rows={gov.members?.content || []}
          getRowKey={(m) => m.memberId}
          emptyTitle="No members found"
          emptyMessage="No members matched your filter in this company tenant."
          columns={[
            { key: 'member', header: 'Member', render: (m) => <div><div className="font-medium">{m.displayName}</div><div className="text-xs text-[#71717A]">{m.maskedEmail}</div></div> },
            { key: 'role', header: 'Role', render: (m) => <span className="font-mono text-xs">{m.companyRole}</span> },
            { key: 'status', header: 'Status', render: (m) => <span className="text-xs font-medium">{m.status}</span> },
            {
              key: 'actions', header: 'Lifecycle', render: (m) => !readOnly && m.principalId && m.companyRole !== 'COMPANY_OWNER' ? (
                <div className="flex items-center gap-1.5">
                  <button type="button" disabled={gov.submitting} onClick={() => void gov.runAction(() => iamCompanyApi.submitMembershipLifecycleRequest(gov.tenantId, { targetPrincipalId: m.principalId, requestKind: 'MEMBERSHIP_SUSPEND', justification: 'Requested from Access Governance console', correlationId: `gov-susp-${m.principalId}-${Date.now()}` }), `Submitted suspension request for ${m.displayName}`)} className={companyRoleStyles.secondaryBtn}>Suspend</button>
                  <button type="button" disabled={gov.submitting} onClick={() => void gov.runAction(() => iamCompanyApi.submitMembershipLifecycleRequest(gov.tenantId, { targetPrincipalId: m.principalId, requestKind: 'MEMBERSHIP_REVOKE', justification: 'Requested from Access Governance console', correlationId: `gov-rev-${m.principalId}-${Date.now()}` }), `Submitted revocation request for ${m.displayName}`)} className="px-2.5 py-1.5 rounded-lg text-xs font-medium border border-red-200 text-red-700 hover:bg-red-50 cursor-pointer">Revoke</button>
                </div>
              ) : <span className="text-xs text-[#71717A]">—</span>,
            },
          ]}
        />
      </section>

      {!readOnly && isOwner && (
        <form onSubmit={(e) => { e.preventDefault(); if (!proposedOwnerId) return; void gov.runAction(() => iamCompanyApi.submitOwnershipTransferRequest(gov.tenantId, { proposedOwnerPrincipalId: Number(proposedOwnerId), justification: ownerJust, correlationId: `gov-own-${Date.now()}` }), 'Submitted company ownership transfer request'); setOwnerJust(''); }} className={`${companyRoleStyles.card} space-y-3`}>
          <h2 className={companyRoleStyles.sectionTitle}>Governed Ownership Transfer Request</h2>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <select required value={proposedOwnerId} onChange={(e) => setProposedOwnerId(e.target.value)} aria-label="Select proposed owner" className={companyRoleStyles.input}>
              <option value="">Select active member...</option>
              {transferCandidates.map((m) => <option key={m.principalId} value={m.principalId}>{m.displayName} ({m.companyRole})</option>)}
            </select>
            <input required value={ownerJust} onChange={(e) => setOwnerJust(e.target.value)} placeholder="Governance justification..." aria-label="Transfer justification" className={`${companyRoleStyles.input} sm:col-span-2`} />
          </div>
          <button type="submit" disabled={gov.submitting || !proposedOwnerId} className={companyRoleStyles.primaryBtn}>Request Ownership Transfer</button>
        </form>
      )}

      <CompanyGovernanceRequestsPanel
        requests={gov.requests?.content || []}
        readOnly={readOnly}
        submitting={gov.submitting}
        onApprove={(r) => void gov.runAction(() => iamCompanyApi.decideRequest(gov.tenantId, r.id, { expectedVersion: r.version, approve: true, reason: 'Approved by reviewer', correlationId: `gov-app-${r.id}-${Date.now()}` }), `Approved ${r.requestCode}`)}
        onReject={(r) => void gov.runAction(() => iamCompanyApi.decideRequest(gov.tenantId, r.id, { expectedVersion: r.version, approve: false, reason: 'Rejected by reviewer', correlationId: `gov-rej-${r.id}-${Date.now()}` }), `Rejected ${r.requestCode}`)}
        onExecute={(r) => void gov.runAction(() => iamCompanyApi.executeRequest(gov.tenantId, r.id, { expectedVersion: r.version, reason: 'Execute approved request', correlationId: `gov-exec-${r.id}-${Date.now()}` }), `Executed ${r.requestCode}`)}
      />
    </div>
  );
};
