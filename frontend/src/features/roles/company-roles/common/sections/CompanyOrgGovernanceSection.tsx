import React, { useState } from 'react';
import { Network, RefreshCw } from 'lucide-react';
import { iamCompanyApi } from '../api/iam-company.api';
import { useCompanyGovernance } from '../hooks/useCompanyGovernance';
import { companyRoleStyles } from '../styles/company-roles.styles';
import { CompanyStateBanner } from '../components/feedback/CompanyStateBanner';
import { OrgUnitMembersPanel } from '../components/governance/OrgUnitMembersPanel';
import type { OrgComparison, OrgUnitMemberItem, OrgUnitType } from '../types/iam-company.types';

export const CompanyOrgGovernanceSection: React.FC<{ activeRole: string }> = ({ activeRole }) => {
  const gov = useCompanyGovernance();
  const [unitType, setUnitType] = useState<OrgUnitType>('DEPARTMENT');
  const [unitCode, setUnitCode] = useState('');
  const [name, setName] = useState('');
  const [parentUnitId, setParentUnitId] = useState('');
  const [reparentUnitId, setReparentUnitId] = useState('');
  const [reparentParentId, setReparentParentId] = useState('');
  const [leftUnitId, setLeftUnitId] = useState('');
  const [rightUnitId, setRightUnitId] = useState('');
  const [comparison, setComparison] = useState<OrgComparison | null>(null);
  const [compareError, setCompareError] = useState<string | null>(null);
  const [selectedUnitId, setSelectedUnitId] = useState<number | null>(null);
  const [unitMembers, setUnitMembers] = useState<OrgUnitMemberItem[]>([]);
  const [loadingMembers, setLoadingMembers] = useState(false);
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN' || Boolean(gov.dashboard?.readOnlyActor);

  if (gov.resolvingTenant || (gov.loading && !gov.dashboard)) return <CompanyStateBanner variant="loading" title="Loading Organization Governance" />;
  if (!gov.tenantId) return <CompanyStateBanner variant="empty" title="No Authorized Company" message="No active company tenant was found for your session." />;
  if (gov.error && !gov.dashboard) return <CompanyStateBanner variant="error" title="Unable to load organization governance" message={gov.error} onRetry={gov.refresh} />;

  const loadUnitMembers = async (unitId: number) => {
    setSelectedUnitId(unitId);
    setLoadingMembers(true);
    try { setUnitMembers(await iamCompanyApi.listOrgUnitMembers(gov.tenantId, unitId)); }
    catch { setUnitMembers([]); }
    finally { setLoadingMembers(false); }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="font-display text-lg font-semibold tracking-tight">Organization Governance</h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Departments, teams, branches, hierarchy reparenting, member assignments, and isolation.</p>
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

      {gov.error && <CompanyStateBanner variant="error" title="Operation failed" message={gov.error} />}
      {gov.message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs text-emerald-800">{gov.message}</div>}

      <section aria-labelledby="org-units-list" className={companyRoleStyles.card}>
        <h2 id="org-units-list" className={`${companyRoleStyles.sectionTitle} inline-flex items-center gap-2 mb-3`}><Network className="w-4 h-4 text-[#2563EB]" /> Organizational Units ({gov.orgUnits.length})</h2>
        {gov.orgUnits.length === 0 ? <p className="text-xs text-[#71717A]">No organizational units created yet.</p> : (
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {gov.orgUnits.map((u) => (
              <button key={u.id} type="button" onClick={() => void loadUnitMembers(u.id)} className={`text-left rounded-xl border p-3 transition-colors cursor-pointer ${selectedUnitId === u.id ? 'border-[#2563EB] bg-blue-50/40 dark:bg-blue-950/20' : 'border-[#E4E4E7] dark:border-[#27272A]'}`}>
                <div className="font-mono text-xs font-semibold">#{u.id} · {u.unitCode} ({u.unitType})</div>
                <div className="mt-0.5 text-sm font-medium">{u.name}</div>
                <div className="mt-1 text-xs text-[#71717A]">Parent: {u.parentUnitId ?? 'Root'} · Members: {u.memberCount} · {u.status}</div>
              </button>
            ))}
          </div>
        )}
      </section>

      <OrgUnitMembersPanel
        orgUnits={gov.orgUnits}
        companyMembers={gov.members?.content || []}
        selectedUnitId={selectedUnitId}
        unitMembers={unitMembers}
        loadingMembers={loadingMembers}
        readOnly={readOnly}
        submitting={gov.submitting}
        onSelectUnit={(id) => void loadUnitMembers(id)}
        onAssignMember={(unitId, principalId, orgRole) => void gov.runAction(async () => { await iamCompanyApi.assignOrgMember(gov.tenantId, unitId, { principalId, orgRole, correlationId: `org-asgn-${Date.now()}` }); await loadUnitMembers(unitId); }, 'Member assigned to unit')}
        onTransferMember={(src, dst, principalId, orgRole) => void gov.runAction(async () => { await iamCompanyApi.transferOrgMember(gov.tenantId, { sourceUnitId: src, targetUnitId: dst, principalId, orgRole, correlationId: `org-xfer-${Date.now()}` }); await loadUnitMembers(src); }, 'Member transferred between units')}
      />

      {!readOnly && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          <form onSubmit={(e) => { e.preventDefault(); void gov.runAction(() => iamCompanyApi.createOrgUnit(gov.tenantId, { parentUnitId: parentUnitId ? Number(parentUnitId) : null, unitType, unitCode, name, correlationId: `org-new-${Date.now()}` }), `Created ${unitType} ${unitCode}`); setUnitCode(''); setName(''); }} className={`${companyRoleStyles.card} space-y-3`}>
            <h2 className={companyRoleStyles.sectionTitle}>Create Organizational Unit</h2>
            <div className="grid gap-2.5 sm:grid-cols-2">
              <select value={unitType} onChange={(e) => setUnitType(e.target.value as OrgUnitType)} className={companyRoleStyles.input}>
                {(['DEPARTMENT', 'TEAM', 'BRANCH', 'WORKSPACE'] as const).map((t) => <option key={t} value={t}>{t}</option>)}
              </select>
              <input required value={unitCode} onChange={(e) => setUnitCode(e.target.value.toUpperCase())} placeholder="Unit code (e.g. ENG)" className={companyRoleStyles.input} />
              <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="Unit name" className={companyRoleStyles.input} />
              <select value={parentUnitId} onChange={(e) => setParentUnitId(e.target.value)} className={companyRoleStyles.input}>
                <option value="">Root (no parent)</option>
                {gov.orgUnits.map((u) => <option key={u.id} value={u.id}>{u.unitCode} — {u.name}</option>)}
              </select>
            </div>
            <button type="submit" disabled={gov.submitting} className={companyRoleStyles.primaryBtn}>Create Unit</button>
          </form>

          <form onSubmit={(e) => { e.preventDefault(); if (!reparentUnitId) return; void gov.runAction(() => iamCompanyApi.reparentOrgUnit(gov.tenantId, Number(reparentUnitId), reparentParentId ? Number(reparentParentId) : null, `org-rep-${Date.now()}`), 'Updated unit hierarchy'); }} className={`${companyRoleStyles.card} space-y-3`}>
            <h2 className={companyRoleStyles.sectionTitle}>Reparent Organizational Unit</h2>
            <div className="grid gap-2.5 sm:grid-cols-2">
              <select required value={reparentUnitId} onChange={(e) => setReparentUnitId(e.target.value)} aria-label="Unit to move" className={companyRoleStyles.input}>
                <option value="">Select unit to move...</option>
                {gov.orgUnits.map((u) => <option key={u.id} value={u.id}>{u.unitCode} — {u.name}</option>)}
              </select>
              <select value={reparentParentId} onChange={(e) => setReparentParentId(e.target.value)} aria-label="New parent unit" className={companyRoleStyles.input}>
                <option value="">Move to Root</option>
                {gov.orgUnits.filter((u) => String(u.id) !== reparentUnitId).map((u) => <option key={u.id} value={u.id}>{u.unitCode} — {u.name}</option>)}
              </select>
            </div>
            <button type="submit" disabled={gov.submitting || !reparentUnitId} className={companyRoleStyles.primaryBtn}>Reparent Unit</button>
          </form>
        </div>
      )}

      <section aria-labelledby="org-compare-title" className={`${companyRoleStyles.card} space-y-3`}>
        <h2 id="org-compare-title" className={companyRoleStyles.sectionTitle}>Compare Organizational Unit Access</h2>
        <div className="flex flex-wrap gap-2.5">
          <select value={leftUnitId} onChange={(e) => setLeftUnitId(e.target.value)} aria-label="Left unit" className={`${companyRoleStyles.input} !w-auto`}>
            <option value="">Left unit...</option>
            {gov.orgUnits.map((u) => <option key={u.id} value={u.id}>{u.unitCode} — {u.name}</option>)}
          </select>
          <select value={rightUnitId} onChange={(e) => setRightUnitId(e.target.value)} aria-label="Right unit" className={`${companyRoleStyles.input} !w-auto`}>
            <option value="">Right unit...</option>
            {gov.orgUnits.map((u) => <option key={u.id} value={u.id}>{u.unitCode} — {u.name}</option>)}
          </select>
          <button type="button" disabled={!leftUnitId || !rightUnitId} onClick={() => { setCompareError(null); void iamCompanyApi.compareOrgUnits(gov.tenantId, Number(leftUnitId), Number(rightUnitId)).then(setComparison).catch((err) => setCompareError(err instanceof Error ? err.message : 'Comparison failed.')); }} className={companyRoleStyles.primaryBtn}>Compare</button>
        </div>
        {compareError && <p className="text-xs text-red-600">{compareError}</p>}
        {comparison && <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Shared members: <strong>{comparison.sharedPrincipalIds.length}</strong> · Left-only: <strong>{comparison.onlyLeftPrincipalIds.length}</strong> · Right-only: <strong>{comparison.onlyRightPrincipalIds.length}</strong></p>}
      </section>
    </div>
  );
};
