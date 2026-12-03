import React, { useState } from 'react';
import { Lock, RefreshCw } from 'lucide-react';
import { iamCompanyApi } from '../api/iam-company.api';
import { useCompanyGovernance } from '../hooks/useCompanyGovernance';

interface Props {
  activeRole: string;
}

export const CompanyCustomRolesSection: React.FC<Props> = ({ activeRole }) => {
  const { tenantId, customRoles, loading, submitting, error, message, refresh, runAction } = useCompanyGovernance();
  const [roleCode, setRoleCode] = useState('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [permKeys, setPermKeys] = useState('');
  const [justification, setJustification] = useState('');
  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';

  return (
    <section aria-labelledby="company-custom-roles-heading" className="space-y-5 text-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="company-custom-roles-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Company Custom Role Management
          </h1>
          <p className="mt-1 text-slate-500">
            Platform vs. company-defined roles, permission ceiling enforcement, and governed custom role requests (Module 54)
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

      <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 overflow-x-auto">
        <table className="w-full text-left">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
              <th className="py-2 pr-3">Role Code</th>
              <th className="py-2 pr-3">Origin</th>
              <th className="py-2 pr-3">Status</th>
              <th className="py-2">Description</th>
            </tr>
          </thead>
          <tbody>
            {customRoles.map((r) => (
              <tr key={`${r.originKind}-${r.roleCode}`} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                <td className="py-2 pr-3 font-mono font-semibold">
                  {r.roleCode} {r.protectedRole && <Lock className="ml-1 inline h-3 w-3 text-rose-600" />}
                </td>
                <td className="py-2 pr-3">{r.originKind}</td>
                <td className="py-2 pr-3">{r.status}</td>
                <td className="py-2 text-slate-600 dark:text-slate-300">{r.description}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {!readOnly && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            void runAction(
              () =>
                iamCompanyApi.submitCustomRoleRequest(tenantId, 'CUSTOM_ROLE_CREATE', {
                  roleCode,
                  name,
                  classification: 'COMPANY',
                  description,
                  permissionKeys: permKeys
                    .split(',')
                    .map((s) => s.trim())
                    .filter(Boolean),
                  justification,
                  correlationId: `m54-cr-${Date.now()}`,
                }),
              `Submitted custom role request for ${roleCode}`,
            );
          }}
          className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 dark:border-slate-800 dark:bg-slate-900"
        >
          <h2 className="text-sm font-semibold">Request New Company Custom Role</h2>
          <div className="grid gap-2 sm:grid-cols-2">
            <input required value={roleCode} onChange={(e) => setRoleCode(e.target.value.toUpperCase())} placeholder="Role code (e.g. TALENT_COORDINATOR)" className="rounded-lg border px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="Display name" className="rounded-lg border px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
          </div>
          <input required value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Description..." className="w-full rounded-lg border px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
          <input value={permKeys} onChange={(e) => setPermKeys(e.target.value)} placeholder="Comma-separated permission keys (within company ceiling)" className="w-full rounded-lg border px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
          <div className="flex gap-2">
            <input required value={justification} onChange={(e) => setJustification(e.target.value)} placeholder="Governance justification..." className="flex-1 rounded-lg border px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
            <button type="submit" disabled={submitting} className="rounded-lg bg-blue-600 px-3 py-1.5 font-semibold text-white disabled:opacity-50">
              Submit Request
            </button>
          </div>
        </form>
      )}
    </section>
  );
};
