import { useState } from 'react';
import type { IamMigrationCount } from '../../../types/iam-migration.types';
import { useIamMigrationInventory } from '../../../hooks/useIamMigrationInventory';

interface RoleRow { source: string; code: string; status: string; records: number; }

function exportRows(rows: RoleRow[]) {
  const safe = (value: string | number) => {
    const text = String(value);
    const guarded = /^[=+\-@\t\r]/.test(text) ? `'${text}` : text;
    return `"${guarded.replaceAll('"', '""')}"`;
  };
  const csv = ['source,code,status,records', ...rows.map((row) =>
    [row.source, row.code, row.status, row.records].map(safe).join(','))].join('\r\n');
  const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = 'iam-role-inventory.csv';
  link.click();
  URL.revokeObjectURL(url);
}

function CountTable({ title, rows }: { title: string; rows: IamMigrationCount[] }) {
  return <div className="min-w-0">
    <h3 className="mb-2 text-sm font-semibold text-slate-900">{title}</h3>
    {rows.length === 0 ? <p className="text-sm text-slate-600">No records found.</p> :
      <div className="overflow-x-auto"><table className="w-full text-left text-sm">
        <thead><tr className="border-b text-xs text-slate-600"><th className="py-2 pr-3">Role</th><th className="py-2 pr-3">Status</th><th className="py-2 text-right">Records</th></tr></thead>
        <tbody>{rows.map((row) => <tr key={`${row.code}:${row.status}`} className="border-b last:border-0">
          <td className="py-2 pr-3 font-mono text-xs">{row.code}</td><td className="py-2 pr-3">{row.status}</td>
          <td className="py-2 text-right tabular-nums">{row.records}</td>
        </tr>)}</tbody>
      </table></div>}
  </div>;
}

export function IamMigrationPreflightPanel() {
  const { inventory, loading, error, refresh } = useIamMigrationInventory();
  const [search, setSearch] = useState('');
  const rows: RoleRow[] = inventory ? [
    ...inventory.platformDefinitions.map((code) => ({ source: 'Role.java', code, status: 'DEFINED', records: inventory.userRoles.filter((row) => row.code === code).reduce((count, row) => count + row.records, 0) })),
    ...inventory.companyDefinitions.map((code) => ({ source: 'CompanyRole.java', code, status: 'DEFINED', records: inventory.companyMembershipRoles.filter((row) => row.code === code).reduce((count, row) => count + row.records, 0) })),
    ...inventory.canonicalRoles.map((row) => ({ source: 'iam_canonical_roles', ...row })),
    ...inventory.customCompanyRoles.map((row) => ({ source: 'iam_m54_company_custom_roles', ...row })),
  ] : [];
  const filtered = rows.filter((row) => `${row.source} ${row.code} ${row.status}`.toLowerCase().includes(search.toLowerCase().trim()));
  return <section aria-labelledby="iam-migration-preflight" aria-busy={loading} className="mt-4 rounded-2xl border border-slate-200 bg-white p-5">
    <div className="flex flex-wrap items-start justify-between gap-3">
      <div><h2 id="iam-migration-preflight" className="font-semibold text-slate-900">Role inventory and migration preflight</h2>
        <p className="mt-1 text-sm text-slate-600">Live enum and database inventory. Counts show records, not verified access or functional coverage.</p></div>
      <button type="button" onClick={() => void refresh()} disabled={loading}
        className="rounded-lg border border-slate-300 px-3 py-2 text-sm font-medium text-slate-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-blue-600 disabled:opacity-50">Refresh counts</button>
    </div>
    {loading && <p role="status" className="mt-4 text-sm text-slate-600">Loading migration inventory…</p>}
    {error && <div role="alert" className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</div>}
    {inventory && <div className="mt-4 space-y-4">
      <p className="text-sm font-semibold text-amber-800">Migration decision: {inventory.migrationDecision}</p>
      <div className="flex flex-wrap items-end gap-3">
        <label className="text-sm font-medium text-slate-700">Filter roles
          <input value={search} onChange={(event) => setSearch(event.target.value)} type="search"
            className="mt-1 block rounded-lg border border-slate-300 px-3 py-2 text-sm focus-visible:outline focus-visible:outline-2 focus-visible:outline-blue-600" />
        </label>
        <button type="button" onClick={() => exportRows(filtered)} disabled={filtered.length === 0}
          className="rounded-lg border border-slate-300 px-3 py-2 text-sm font-medium text-slate-800 focus-visible:outline focus-visible:outline-2 focus-visible:outline-blue-600 disabled:opacity-50">Export visible CSV</button>
      </div>
      <div className="max-h-80 overflow-auto rounded-lg border border-slate-200">
        <table className="w-full text-left text-sm"><thead className="sticky top-0 bg-slate-50 text-xs text-slate-600"><tr>
          <th className="p-2">Source</th><th className="p-2">Role code</th><th className="p-2">State</th><th className="p-2 text-right">Records</th>
        </tr></thead><tbody>{filtered.map((row) => <tr key={`${row.source}:${row.code}:${row.status}`} className="border-t border-slate-100">
          <td className="p-2">{row.source}</td><td className="p-2 font-mono text-xs">{row.code}</td><td className="p-2">{row.status}</td><td className="p-2 text-right tabular-nums">{row.records}</td>
        </tr>)}</tbody></table>
        {filtered.length === 0 && <p className="p-3 text-sm text-slate-600">No roles match this filter.</p>}
      </div>
      <dl className="grid grid-cols-2 gap-3 text-sm sm:grid-cols-3">
        {[
          ['Platform role definitions', inventory.platformRoleDefinitions],
          ['Company role definitions', inventory.companyRoleDefinitions],
          ['Permission catalog entries', inventory.permissionCatalogEntries],
          ['Canonical assignments', inventory.canonicalAssignments],
          ['Direct permission grants', inventory.directPermissionGrants],
        ].map(([label, value]) => <div key={label} className="rounded-lg bg-slate-50 p-3"><dt className="text-slate-600">{label}</dt><dd className="mt-1 font-semibold tabular-nums text-slate-900">{value}</dd></div>)}
      </dl>
      <div className="grid gap-4 lg:grid-cols-2">
        <CountTable title="Users by platform role" rows={inventory.userRoles} />
        <CountTable title="Company memberships by role" rows={inventory.companyMembershipRoles} />
        <CountTable title="Canonical role lifecycle" rows={inventory.canonicalRoles} />
        <CountTable title="Legacy mapping state" rows={inventory.legacyMappings} />
      </div>
      <div><h3 className="text-sm font-semibold text-slate-900">Execution blockers</h3>
        <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-slate-700">{inventory.blockers.map((blocker) => <li key={blocker}>{blocker}</li>)}</ul></div>
    </div>}
  </section>;
}
