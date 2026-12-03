import React from 'react';
import { Lock, Search, Shield } from 'lucide-react';
import type { PagedResult } from '../../../types/iam-admin.types';
import type { PermissionCatalogItem } from '../../../types/iam-matrix.types';

interface Props {
  permissions: PagedResult<PermissionCatalogItem> | null;
  domains: string[];
  search: string;
  onSearchChange: (v: string) => void;
  domain: string;
  onDomainChange: (v: string) => void;
  sensitivity: string;
  onSensitivityChange: (v: string) => void;
  lifecycleStatus: string;
  onLifecycleChange: (v: string) => void;
  protectedOnly: boolean;
  onProtectedOnlyChange: (v: boolean) => void;
  nonDelegableOnly: boolean;
  onNonDelegableOnlyChange: (v: boolean) => void;
  page: number;
  onPageChange: (p: number) => void;
  onSelectPermission: (key: string) => void;
}

export const PermissionCatalogTable: React.FC<Props> = ({
  permissions,
  domains,
  search,
  onSearchChange,
  domain,
  onDomainChange,
  sensitivity,
  onSensitivityChange,
  lifecycleStatus,
  onLifecycleChange,
  protectedOnly,
  onProtectedOnlyChange,
  nonDelegableOnly,
  onNonDelegableOnlyChange,
  page,
  onPageChange,
  onSelectPermission,
}) => {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
      <div className="flex flex-wrap items-center gap-2.5">
        <div className="relative min-w-[220px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-3.5 w-3.5 text-slate-400" aria-hidden="true" />
          <input
            type="search"
            value={search}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder="Search permission key, resource, description..."
            aria-label="Search permission catalog"
            className="w-full rounded-xl border border-slate-200 bg-slate-50 py-1.5 pl-8 pr-3 text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-800 dark:text-white"
          />
        </div>

        <select
          value={domain}
          onChange={(e) => onDomainChange(e.target.value)}
          aria-label="Filter by domain"
          className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-800"
        >
          <option value="">All Domains</option>
          {domains.map((d) => (
            <option key={d} value={d}>
              {d}
            </option>
          ))}
        </select>

        <select
          value={sensitivity}
          onChange={(e) => onSensitivityChange(e.target.value)}
          aria-label="Filter by sensitivity"
          className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-800"
        >
          <option value="">All Sensitivities</option>
          {['STANDARD', 'SENSITIVE', 'HIGH_RISK', 'PROTECTED'].map((s) => (
            <option key={s} value={s}>
              {s}
            </option>
          ))}
        </select>

        <select
          value={lifecycleStatus}
          onChange={(e) => onLifecycleChange(e.target.value)}
          aria-label="Filter by lifecycle"
          className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5 text-xs dark:border-slate-700 dark:bg-slate-800"
        >
          <option value="">All Lifecycles</option>
          {['REGISTERED', 'DRAFT', 'DEPRECATED', 'RETIRED', 'BLOCKED'].map((l) => (
            <option key={l} value={l}>
              {l}
            </option>
          ))}
        </select>

        <label className="inline-flex items-center gap-1.5 text-xs">
          <input type="checkbox" checked={protectedOnly} onChange={(e) => onProtectedOnlyChange(e.target.checked)} />
          Protected
        </label>
        <label className="inline-flex items-center gap-1.5 text-xs">
          <input
            type="checkbox"
            checked={nonDelegableOnly}
            onChange={(e) => onNonDelegableOnlyChange(e.target.checked)}
          />
          Non-delegable
        </label>
      </div>

      <div className="mt-4 overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
              <th className="py-2 pr-3">Permission Key</th>
              <th className="py-2 pr-3">Domain / Resource</th>
              <th className="py-2 pr-3">Restrictions</th>
              <th className="py-2 pr-3">Lifecycle</th>
              <th className="py-2 pr-3">Roles</th>
              <th className="py-2 text-right">Inspect</th>
            </tr>
          </thead>
          <tbody>
            {!permissions || permissions.content.length === 0 ? (
              <tr>
                <td colSpan={6} className="py-6 text-center text-slate-500">
                  No permissions match the active filters.
                </td>
              </tr>
            ) : (
              permissions.content.map((p) => (
                <tr key={p.permissionKey} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                  <td className="py-2 pr-3">
                    <div className="font-mono font-semibold text-slate-900 dark:text-white">{p.permissionKey}</div>
                    <div className="line-clamp-1 text-[11px] text-slate-500">{p.description}</div>
                  </td>
                  <td className="py-2 pr-3">
                    <span className="font-medium">{p.domain}</span>
                    <span className="block text-[11px] text-slate-500">
                      {p.resource}:{p.action}
                    </span>
                  </td>
                  <td className="py-2 pr-3">
                    <div className="flex flex-wrap gap-1">
                      {p.protectedPermission ? (
                        <span className="inline-flex items-center gap-1 rounded-full bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-800">
                          <Lock className="h-3 w-3" /> PROTECTED
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2 py-0.5 text-[10px] font-semibold text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                          <Shield className="h-3 w-3" /> {p.sensitivity}
                        </span>
                      )}
                      {p.nonDelegable && (
                        <span className="rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-semibold text-amber-800">
                          NON-DELEGABLE
                        </span>
                      )}
                    </div>
                  </td>
                  <td className="py-2 pr-3">{p.lifecycleStatus}</td>
                  <td className="py-2 pr-3">{p.assignedRoleCount}</td>
                  <td className="py-2 text-right">
                    <button
                      type="button"
                      onClick={() => onSelectPermission(p.permissionKey)}
                      className="rounded-lg border border-slate-200 px-2.5 py-1 text-[11px] font-semibold hover:bg-slate-50 dark:border-slate-700"
                    >
                      Details
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {permissions && permissions.totalPages > 1 && (
        <div className="mt-3 flex items-center justify-between text-xs text-slate-500">
          <span>
            Page {permissions.page + 1} of {permissions.totalPages} ({permissions.totalElements} permissions)
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={permissions.first}
              onClick={() => onPageChange(Math.max(0, page - 1))}
              className="rounded-lg border border-slate-200 px-2.5 py-1 disabled:opacity-40 dark:border-slate-700"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={permissions.last}
              onClick={() => onPageChange(page + 1)}
              className="rounded-lg border border-slate-200 px-2.5 py-1 disabled:opacity-40 dark:border-slate-700"
            >
              Next
            </button>
          </div>
        </div>
      )}
    </div>
  );
};
