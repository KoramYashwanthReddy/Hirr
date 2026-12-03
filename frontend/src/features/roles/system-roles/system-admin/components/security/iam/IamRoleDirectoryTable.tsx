import React from 'react';
import { Lock, Search, Shield } from 'lucide-react';
import type { PagedResult, SystemRoleSummary } from '../../../types/iam-admin.types';

interface Props {
  roles: PagedResult<SystemRoleSummary> | null;
  search: string;
  onSearchChange: (v: string) => void;
  scopeType: string;
  onScopeChange: (v: string) => void;
  classification: string;
  onClassificationChange: (v: string) => void;
  lifecycle: string;
  onLifecycleChange: (v: string) => void;
  protectedOnly: boolean;
  onProtectedOnlyChange: (v: boolean) => void;
  sortBy: string;
  onSortByChange: (v: string) => void;
  sortDir: 'asc' | 'desc';
  onSortDirToggle: () => void;
  page: number;
  onPageChange: (p: number) => void;
  onSelectRole: (roleId: number) => void;
}

export const IamRoleDirectoryTable: React.FC<Props> = ({
  roles,
  search,
  onSearchChange,
  scopeType,
  onScopeChange,
  classification,
  onClassificationChange,
  lifecycle,
  onLifecycleChange,
  protectedOnly,
  onProtectedOnlyChange,
  sortBy,
  onSortByChange,
  sortDir,
  onSortDirToggle,
  page,
  onPageChange,
  onSelectRole,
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
            placeholder="Search canonical ID, code, classification..."
            aria-label="Search system roles"
            className="w-full rounded-xl border border-slate-200 bg-slate-50 py-1.5 pl-8 pr-3 text-xs text-slate-900 focus:border-blue-500 focus:outline-none dark:border-slate-700 dark:bg-slate-800 dark:text-white"
          />
        </div>

        <select
          value={scopeType}
          onChange={(e) => onScopeChange(e.target.value)}
          aria-label="Filter by scope"
          className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
        >
          <option value="">All Scopes</option>
          <option value="PLATFORM">PLATFORM</option>
          <option value="TENANT">TENANT</option>
        </select>

        <select
          value={classification}
          onChange={(e) => onClassificationChange(e.target.value)}
          aria-label="Filter by classification"
          className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
        >
          <option value="">All Classifications</option>
          {['PLATFORM', 'SYSTEM', 'COMPANY', 'SECURITY', 'SUPPORT', 'BILLING', 'RECRUITMENT', 'SPECIALIST', 'GENERAL'].map(
            (c) => (
              <option key={c} value={c}>
                {c}
              </option>
            ),
          )}
        </select>

        <select
          value={lifecycle}
          onChange={(e) => onLifecycleChange(e.target.value)}
          aria-label="Filter by lifecycle"
          className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
        >
          <option value="">All Lifecycles</option>
          {['DRAFT', 'REVIEWED', 'ACTIVE', 'SUSPENDED', 'DEPRECATED', 'RETIRED', 'ARCHIVED', 'DISCOVERED'].map((l) => (
            <option key={l} value={l}>
              {l}
            </option>
          ))}
        </select>

        <label className="inline-flex items-center gap-1.5 text-xs text-slate-700 dark:text-slate-300">
          <input
            type="checkbox"
            checked={protectedOnly}
            onChange={(e) => onProtectedOnlyChange(e.target.checked)}
            className="rounded border-slate-300"
          />
          Protected only
        </label>

        <div className="flex items-center gap-1">
          <select
            value={sortBy}
            onChange={(e) => onSortByChange(e.target.value)}
            aria-label="Sort roles by"
            className="rounded-xl border border-slate-200 bg-white px-2.5 py-1.5 text-xs text-slate-700 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
          >
            <option value="canonicalId">Canonical ID</option>
            <option value="classification">Classification</option>
            <option value="lifecycle">Lifecycle</option>
            <option value="activeAssignmentsCount">Assignments</option>
          </select>
          <button
            type="button"
            onClick={onSortDirToggle}
            className="rounded-xl border border-slate-200 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
          >
            {sortDir.toUpperCase()}
          </button>
        </div>
      </div>

      <div className="mt-4 overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
              <th className="py-2 pr-3">Canonical Role</th>
              <th className="py-2 pr-3">Scope / Class</th>
              <th className="py-2 pr-3">Protection</th>
              <th className="py-2 pr-3">Lifecycle</th>
              <th className="py-2 pr-3">Published / Effective</th>
              <th className="py-2 pr-3">Assignments</th>
              <th className="py-2 text-right">Inspect</th>
            </tr>
          </thead>
          <tbody>
            {!roles || roles.content.length === 0 ? (
              <tr>
                <td colSpan={7} className="py-6 text-center text-slate-500">
                  No roles match the current filters.
                </td>
              </tr>
            ) : (
              roles.content.map((role) => (
                <tr key={role.canonicalId} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                  <td className="py-2.5 pr-3">
                    <div className="font-mono font-semibold text-slate-900 dark:text-white">{role.canonicalId}</div>
                    <div className="line-clamp-1 text-[11px] text-slate-500">{role.description}</div>
                  </td>
                  <td className="py-2.5 pr-3">
                    <span className="font-medium text-slate-800 dark:text-slate-200">{role.scopeType}</span>
                    <span className="block text-[11px] text-slate-500">{role.classification}</span>
                  </td>
                  <td className="py-2.5 pr-3">
                    {role.protectedRole || role.reservedSystemRole ? (
                      <span className="inline-flex items-center gap-1 rounded-full bg-rose-100 px-2 py-0.5 text-[10px] font-bold text-rose-800 dark:bg-rose-950/50 dark:text-rose-300">
                        <Lock className="h-3 w-3" aria-hidden="true" />
                        {role.reservedSystemRole ? 'RESERVED' : 'PROTECTED'}
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2 py-0.5 text-[10px] font-semibold text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                        <Shield className="h-3 w-3" aria-hidden="true" />
                        STANDARD
                      </span>
                    )}
                  </td>
                  <td className="py-2.5 pr-3">
                    <span className="rounded-full bg-blue-50 px-2 py-0.5 text-[10px] font-bold text-blue-700 dark:bg-blue-950/50 dark:text-blue-300">
                      {role.lifecycle}
                    </span>
                  </td>
                  <td className="py-2.5 pr-3 text-[11px] text-slate-600 dark:text-slate-300">
                    <div>Pub: {role.publishedState}</div>
                    <div>Eff: {role.effectiveState}</div>
                  </td>
                  <td className="py-2.5 pr-3 font-medium text-slate-800 dark:text-slate-200">
                    {role.activeAssignmentsCount} active · {role.legacyMappingCount} maps
                  </td>
                  <td className="py-2.5 text-right">
                    {role.id !== null ? (
                      <button
                        type="button"
                        onClick={() => onSelectRole(role.id!)}
                        className="rounded-lg border border-slate-200 px-2.5 py-1 text-[11px] font-semibold text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
                      >
                        Inspect
                      </button>
                    ) : (
                      <span className="text-[11px] text-slate-400">Enum only</span>
                    )}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {roles && roles.totalPages > 1 && (
        <div className="mt-3 flex items-center justify-between text-xs text-slate-500">
          <span>
            Page {roles.page + 1} of {roles.totalPages} ({roles.totalElements} roles)
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={roles.first}
              onClick={() => onPageChange(Math.max(0, page - 1))}
              className="rounded-lg border border-slate-200 px-2.5 py-1 disabled:opacity-40 dark:border-slate-700"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={roles.last}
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
