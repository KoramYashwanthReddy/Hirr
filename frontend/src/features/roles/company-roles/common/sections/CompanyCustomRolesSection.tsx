import React, { useState } from 'react';
import { Lock, RefreshCw } from 'lucide-react';
import { iamCompanyApi } from '../api/iam-company.api';
import { useCompanyGovernance } from '../hooks/useCompanyGovernance';
import { companyRoleStyles } from '../styles/company-roles.styles';
import { CompanyStateBanner } from '../components/feedback/CompanyStateBanner';
import { CompanyDataTable } from '../components/tables/CompanyDataTable';
import { CompanyCustomRoleItem, CompanyRequestKind } from '../types/iam-company.types';

export const CompanyCustomRolesSection: React.FC<{ activeRole: string }> = ({ activeRole }) => {
  const gov = useCompanyGovernance();
  const [requestKind, setRequestKind] = useState<CompanyRequestKind>('CUSTOM_ROLE_CREATE');
  const [sourceRoleCode, setSourceRoleCode] = useState('');
  const [roleCode, setRoleCode] = useState('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [permKeys, setPermKeys] = useState('');
  const [justification, setJustification] = useState('');
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN' || Boolean(gov.dashboard?.readOnlyActor);

  if (gov.resolvingTenant || (gov.loading && !gov.dashboard)) {
    return <CompanyStateBanner variant="loading" title="Loading Custom Roles" />;
  }
  if (!gov.tenantId) {
    return <CompanyStateBanner variant="empty" title="No Authorized Company" message="No active company tenant was found for your session." />;
  }
  if (gov.error && !gov.dashboard) {
    return <CompanyStateBanner variant="error" title="Unable to load custom roles" message={gov.error} onRetry={gov.refresh} />;
  }

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    void gov.runAction(
      () =>
        iamCompanyApi.submitCustomRoleRequest(gov.tenantId, requestKind, {
          roleCode,
          name,
          classification: 'COMPANY',
          description,
          permissionKeys: permKeys.split(',').map((s) => s.trim()).filter(Boolean),
          sourceRoleCode: requestKind === 'CUSTOM_ROLE_CLONE' && sourceRoleCode ? sourceRoleCode : undefined,
          justification,
          correlationId: `gov-cr-${Date.now()}`,
        }),
      `Submitted ${requestKind} request for ${roleCode}`,
    );
    setRoleCode('');
    setName('');
    setDescription('');
    setPermKeys('');
    setJustification('');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="font-display text-lg font-semibold tracking-tight">Company Custom Roles</h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">
            Platform vs. company-defined roles, permission ceiling enforcement, and governed role requests.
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

      {gov.error && <CompanyStateBanner variant="error" title="Request failed" message={gov.error} />}
      {gov.message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs text-emerald-800">{gov.message}</div>}
      {gov.dashboard?.permissionCeilingNotes?.[0] && (
        <div className="rounded-xl border border-amber-200 bg-amber-50/70 px-4 py-3 text-xs text-amber-900 dark:border-amber-900 dark:bg-amber-950/20 dark:text-amber-200">
          <strong className="font-semibold">Permission Ceiling:</strong> {gov.dashboard.permissionCeilingNotes[0]}
        </div>
      )}

      <CompanyDataTable<CompanyCustomRoleItem>
        rows={gov.customRoles}
        getRowKey={(r) => `${r.originKind}-${r.roleCode}`}
        emptyTitle="No roles available"
        emptyMessage="No platform or custom roles were returned for this company."
        columns={[
          {
            key: 'code', header: 'Role Code', render: (r) => (
              <span className="font-mono font-semibold text-xs inline-flex items-center gap-1">
                {r.roleCode} {r.protectedRole && <Lock className="w-3 h-3 text-rose-600" aria-label="Protected role" />}
              </span>
            ),
          },
          { key: 'name', header: 'Display Name', render: (r) => <span className="font-medium">{r.name}</span> },
          { key: 'origin', header: 'Origin', render: (r) => <span className="text-xs">{r.originKind}</span> },
          { key: 'status', header: 'Status', render: (r) => <span className="text-xs">{r.status}</span> },
          { key: 'perms', header: 'Permissions', render: (r) => <span className="text-xs text-[#71717A]">{r.permissionKeys?.length || 0} keys</span> },
          { key: 'desc', header: 'Description', render: (r) => <span className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{r.description}</span> },
        ]}
      />

      {!readOnly && (
        <form onSubmit={handleSubmit} className={`${companyRoleStyles.card} space-y-4`}>
          <h2 className={companyRoleStyles.sectionTitle}>Request Company Custom Role</h2>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <select value={requestKind} onChange={(e) => setRequestKind(e.target.value as CompanyRequestKind)} aria-label="Request kind" className={companyRoleStyles.input}>
              <option value="CUSTOM_ROLE_CREATE">Create New Role</option>
              <option value="CUSTOM_ROLE_CLONE">Clone Existing Role</option>
            </select>
            <input required value={roleCode} onChange={(e) => setRoleCode(e.target.value.toUpperCase())} placeholder="Role code (e.g. TALENT_COORDINATOR)" aria-label="Role code" className={companyRoleStyles.input} />
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="Display name" aria-label="Display name" className={companyRoleStyles.input} />
          </div>
          {requestKind === 'CUSTOM_ROLE_CLONE' && (
            <select required value={sourceRoleCode} onChange={(e) => setSourceRoleCode(e.target.value)} aria-label="Source role to clone" className={companyRoleStyles.input}>
              <option value="">Select source role to clone...</option>
              {gov.customRoles.map((r) => <option key={`${r.originKind}-${r.roleCode}`} value={r.roleCode}>{r.roleCode} — {r.name}</option>)}
            </select>
          )}
          <input required value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Role description and scope..." aria-label="Role description" className={companyRoleStyles.input} />
          <input value={permKeys} onChange={(e) => setPermKeys(e.target.value)} placeholder="Comma-separated permission keys (within company ceiling)" aria-label="Permission keys" className={companyRoleStyles.input} />
          <div className="flex flex-col sm:flex-row gap-3">
            <input required value={justification} onChange={(e) => setJustification(e.target.value)} placeholder="Governance justification..." aria-label="Governance justification" className={`${companyRoleStyles.input} flex-1`} />
            <button type="submit" disabled={gov.submitting} className={companyRoleStyles.primaryBtn}>Submit Request</button>
          </div>
        </form>
      )}
    </div>
  );
};
