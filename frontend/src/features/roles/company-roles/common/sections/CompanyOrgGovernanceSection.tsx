import React, { useState } from 'react';
import { Network, RefreshCw } from 'lucide-react';
import { iamCompanyApi } from '../api/iam-company.api';
import { useCompanyGovernance } from '../hooks/useCompanyGovernance';
import type { OrgComparison, OrgUnitType } from '../types/iam-company.types';

interface Props {
  activeRole: string;
}

export const CompanyOrgGovernanceSection: React.FC<Props> = ({ activeRole }) => {
  const { tenantId, orgUnits, loading, submitting, error, message, refresh, runAction } = useCompanyGovernance();
  const [unitType, setUnitType] = useState<OrgUnitType>('DEPARTMENT');
  const [unitCode, setUnitCode] = useState('');
  const [name, setName] = useState('');
  const [parentUnitId, setParentUnitId] = useState('');
  const [leftUnitId, setLeftUnitId] = useState('');
  const [rightUnitId, setRightUnitId] = useState('');
  const [comparison, setComparison] = useState<OrgComparison | null>(null);
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';

  return (
    <section aria-labelledby="company-org-governance-heading" className="space-y-5 text-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="company-org-governance-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Organization Governance Workspace
          </h1>
          <p className="mt-1 text-slate-500">
            Departments, teams, branches, workspaces, hierarchy validation, and member isolation (Module 54)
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

      {error && <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-rose-800">{error}</div>}
      {message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-emerald-800">{message}</div>}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="inline-flex items-center gap-1.5 text-sm font-semibold">
          <Network className="h-4 w-4 text-blue-600" />
          Organizational Units ({orgUnits.length})
        </h2>
        {orgUnits.length === 0 ? (
          <p className="mt-3 text-slate-500">No organizational units created yet.</p>
        ) : (
          <div className="mt-3 grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
            {orgUnits.map((u) => (
              <div key={u.id} className="rounded-xl border border-slate-200 p-3 dark:border-slate-800">
                <div className="font-mono font-semibold">
                  #{u.id} · {u.unitCode} ({u.unitType})
                </div>
                <div className="mt-0.5 font-medium">{u.name}</div>
                <div className="mt-1 text-slate-500">
                  Parent: {u.parentUnitId ?? 'Root'} · Members: {u.memberCount} · {u.status}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {!readOnly && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            void runAction(
              () =>
                iamCompanyApi.createOrgUnit(tenantId, {
                  parentUnitId: parentUnitId ? Number(parentUnitId) : null,
                  unitType,
                  unitCode,
                  name,
                  correlationId: `m54-org-${Date.now()}`,
                }),
              `Created ${unitType} ${unitCode}`,
            );
          }}
          className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2.5 dark:border-slate-800 dark:bg-slate-900"
        >
          <h2 className="text-sm font-semibold">Create Organizational Unit</h2>
          <div className="grid gap-2 sm:grid-cols-4">
            <select value={unitType} onChange={(e) => setUnitType(e.target.value as OrgUnitType)} className="rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800">
              {['DEPARTMENT', 'TEAM', 'BRANCH', 'WORKSPACE'].map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
            <input required value={unitCode} onChange={(e) => setUnitCode(e.target.value.toUpperCase())} placeholder="Unit code (e.g. ENG)" className="rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="Unit name" className="rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            <input type="number" value={parentUnitId} onChange={(e) => setParentUnitId(e.target.value)} placeholder="Parent unit ID (optional)" className="rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
          </div>
          <button type="submit" disabled={submitting} className="rounded-lg bg-blue-600 px-3 py-1.5 font-semibold text-white disabled:opacity-50">
            Create Unit
          </button>
        </form>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2.5 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-sm font-semibold">Compare Organizational Unit Access</h2>
        <div className="flex flex-wrap gap-2">
          <input type="number" value={leftUnitId} onChange={(e) => setLeftUnitId(e.target.value)} placeholder="Left unit ID" className="w-36 rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
          <input type="number" value={rightUnitId} onChange={(e) => setRightUnitId(e.target.value)} placeholder="Right unit ID" className="w-36 rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
          <button
            type="button"
            onClick={() => void iamCompanyApi.compareOrgUnits(tenantId, Number(leftUnitId), Number(rightUnitId)).then(setComparison)}
            className="rounded-lg bg-slate-900 px-3 py-1.5 font-semibold text-white dark:bg-blue-600"
          >
            Compare
          </button>
        </div>
        {comparison && (
          <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
            Shared members: {comparison.sharedPrincipalIds.length} · Only left: {comparison.onlyLeftPrincipalIds.length} · Only right:{' '}
            {comparison.onlyRightPrincipalIds.length}
          </div>
        )}
      </div>
    </section>
  );
};
