import React, { useState } from 'react';
import { KeyRound, Search, ShieldAlert } from 'lucide-react';
import { PAGE_SIZE_OPTIONS } from '../../../../data/iam-governance.data';
import type {
  PermissionCompatibilityReadiness, PermissionConstraintReadiness,
  PermissionDefinition, PermissionLifecycleReadiness,
  PermissionRegistryPolicy, PermissionRegistryReadiness,
} from '../../../types/permissions-governance.types';

interface Props {
  query: string;
  onQueryChange: (q: string) => void;
  policy: PermissionRegistryPolicy | null;
  definitions: PermissionDefinition[];
  registryReadiness: PermissionRegistryReadiness | null;
  lifecycleReadiness: PermissionLifecycleReadiness | null;
  constraintReadiness: PermissionConstraintReadiness | null;
  compatibilityReadiness: PermissionCompatibilityReadiness | null;
  loading: boolean;
}

const SENSITIVITY_BADGE: Record<string, string> = {
  PROTECTED: 'bg-red-100 text-red-800 border-red-200',
  HIGH_RISK: 'bg-amber-100 text-amber-800 border-amber-200',
  SENSITIVE: 'bg-sky-100 text-sky-800 border-sky-200',
  STANDARD: 'bg-slate-100 text-slate-700 border-slate-200',
};

const MetricCard: React.FC<{ label: string; value: number; subtitle: string; highlight?: boolean }> = ({
  label, value, subtitle, highlight,
}) => (
  <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
    <p className="text-xs text-slate-500">{label}</p>
    <p className="mt-1 text-2xl font-bold font-space-grotesk text-slate-900">{value}</p>
    <p className={`mt-1 text-xs ${highlight ? 'text-amber-700 font-semibold' : 'text-slate-500'}`}>{subtitle}</p>
  </div>
);

const PermissionRows: React.FC<{ rows: PermissionDefinition[] }> = ({ rows }) => (
  <div className="overflow-x-auto">
    <table className="w-full text-left text-xs">
      <thead>
        <tr className="border-b border-slate-200 text-slate-500">
          <th className="py-2 pr-3">Permission Key</th><th className="py-2 pr-3">Domain</th>
          <th className="py-2 pr-3">Scopes</th><th className="py-2 pr-3">Sensitivity</th>
          <th className="py-2 pr-3">Grantable</th><th className="py-2">Status</th>
        </tr>
      </thead>
      <tbody>
        {rows.map((def) => (
          <tr key={def.canonicalId} className="border-b border-slate-100 last:border-0">
            <td className="py-2 pr-3 font-mono font-medium text-slate-900">{def.key}</td>
            <td className="py-2 pr-3 text-slate-600">{def.owningDomain || def.namespace}</td>
            <td className="py-2 pr-3 text-slate-600">{def.scopes.join(', ')}</td>
            <td className="py-2 pr-3">
              <span className={`inline-block rounded-full border px-2 py-0.5 text-[11px] font-semibold ${SENSITIVITY_BADGE[def.sensitivity] ?? SENSITIVITY_BADGE.STANDARD}`}>
                {def.sensitivity}
              </span>
            </td>
            <td className="py-2 pr-3 text-slate-700">{def.grantable ? 'Yes' : 'No'}</td>
            <td className="py-2 text-slate-700 font-medium">{def.status}</td>
          </tr>
        ))}
      </tbody>
    </table>
  </div>
);

export const PermissionsRegistryPanel: React.FC<Props> = ({
  query, onQueryChange, policy, definitions, registryReadiness,
  lifecycleReadiness, constraintReadiness, compatibilityReadiness, loading,
}) => {
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState<number>(PAGE_SIZE_OPTIONS[0]);
  const totalPages = Math.max(1, Math.ceil(definitions.length / pageSize));
  const safePage = Math.min(page, totalPages - 1);
  const pageRows = definitions.slice(safePage * pageSize, (safePage + 1) * pageSize);

  return (
    <div className="space-y-5">
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <MetricCard label="Permission Definitions" value={registryReadiness?.definitions ?? definitions.length} subtitle={`Gate: ${registryReadiness?.decision ?? 'LOADING'}`} highlight />
        <MetricCard label="Protected Permissions" value={lifecycleReadiness?.protectedPermissions ?? 0} subtitle={`Lifecycle Gate: ${lifecycleReadiness?.decision ?? '—'}`} />
        <MetricCard label="Constraints & Denies" value={(constraintReadiness?.dependencies ?? 0) + (constraintReadiness?.conflicts ?? 0)} subtitle={`Explicit Denials: ${constraintReadiness?.explicitDenials ?? 0}`} />
        <MetricCard label="Compatibility Mappings" value={compatibilityReadiness?.entries ?? 0} subtitle={`Pending Review: ${compatibilityReadiness?.exactPendingReview ?? 0}`} />
      </div>
      {policy && !policy.productionActivationEnabled && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4 text-xs text-amber-900 flex items-start gap-2.5">
          <ShieldAlert className="w-4 h-4 shrink-0 mt-0.5 text-amber-700" />
          <div>
            <p className="font-semibold">Authority Mode: {policy.authorityMode} (Production Activation Disabled)</p>
            <p className="mt-1 text-amber-800">Blockers: {policy.blockers.join(' · ') || 'None'}</p>
          </div>
        </div>
      )}
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2"><KeyRound className="w-4 h-4 text-blue-600" /><h2 className="font-semibold text-slate-900">Canonical Permission Definitions</h2></div>
          <div className="flex items-center gap-2">
            <select aria-label="Rows per page" value={pageSize} onChange={(e) => { setPageSize(Number(e.target.value)); setPage(0); }} className="rounded-xl border border-slate-200 bg-slate-50 px-2.5 py-1.5 text-xs">
              {PAGE_SIZE_OPTIONS.map((opt) => <option key={opt} value={opt}>{opt} / page</option>)}
            </select>
            <div className="relative w-56 sm:w-64">
              <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input type="search" value={query} onChange={(e) => { onQueryChange(e.target.value); setPage(0); }} placeholder="Filter permissions..." aria-label="Filter canonical permissions" className="w-full rounded-xl border border-slate-200 bg-slate-50 pl-8 pr-3 py-1.5 text-xs focus:border-blue-500 focus:bg-white focus:outline-none" />
            </div>
          </div>
        </div>
        {loading ? <p className="text-xs text-slate-500 py-6 text-center">Loading permission registry...</p>
          : pageRows.length === 0 ? <p className="text-xs text-slate-500 py-6 text-center">No permission definitions matched your query.</p>
          : <PermissionRows rows={pageRows} />}
        {definitions.length > pageSize && (
          <div className="flex items-center justify-between text-xs text-slate-600 pt-2 border-t border-slate-100">
            <span>Page {safePage + 1} of {totalPages} ({definitions.length} total)</span>
            <div className="space-x-2">
              <button type="button" disabled={safePage === 0} onClick={() => setPage(safePage - 1)} className="rounded-lg border border-slate-200 px-2.5 py-1 disabled:opacity-40">Prev</button>
              <button type="button" disabled={safePage + 1 >= totalPages} onClick={() => setPage(safePage + 1)} className="rounded-lg border border-slate-200 px-2.5 py-1 disabled:opacity-40">Next</button>
            </div>
          </div>
        )}
      </section>
    </div>
  );
};
