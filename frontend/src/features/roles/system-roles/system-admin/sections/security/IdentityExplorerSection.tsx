import React, { useState } from 'react';
import { RefreshCw, Search, Users } from 'lucide-react';
import { useIdentityExplorer } from '../../hooks/useIdentityExplorer';
import type { IdentityClassification } from '../../types/iam-explorer.types';

interface Props {
  activeRole: string;
}

export const IdentityExplorerSection: React.FC<Props> = () => {
  const {
    identities,
    selectedDetail,
    setSelectedDetail,
    comparison,
    search,
    setSearch,
    classification,
    setClassification,
    activeOnly,
    setActiveOnly,
    page,
    setPage,
    loading,
    error,
    refresh,
    selectIdentity,
    compare,
  } = useIdentityExplorer();

  const [leftId, setLeftId] = useState('1');
  const [rightId, setRightId] = useState('2');

  return (
    <section aria-labelledby="identity-explorer-heading" className="space-y-5 text-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="identity-explorer-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Identity Access Explorer
          </h1>
          <p className="mt-1 text-slate-500">
            Centralized principal discovery, company memberships, direct/inherited roles, temporal &amp; PAM access (Module 53)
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

      <div className="flex flex-wrap items-center gap-2 rounded-2xl border border-slate-200 bg-white p-3 dark:border-slate-800 dark:bg-slate-900">
        <div className="relative min-w-[220px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-3.5 w-3.5 text-slate-400" />
          <input
            type="search"
            value={search}
            onChange={(e) => {
              setPage(0);
              setSearch(e.target.value);
            }}
            placeholder="Search principal ID, masked email, name, role..."
            aria-label="Search identities"
            className="w-full rounded-xl border border-slate-200 bg-slate-50 py-1.5 pl-8 pr-3 dark:border-slate-700 dark:bg-slate-800"
          />
        </div>
        <select
          value={classification}
          onChange={(e) => {
            setPage(0);
            setClassification(e.target.value as IdentityClassification | '');
          }}
          aria-label="Filter by identity classification"
          className="rounded-xl border border-slate-200 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800"
        >
          <option value="">All Classifications</option>
          {['HUMAN', 'ADMINISTRATIVE', 'SERVICE_ACCOUNT', 'MACHINE'].map((c) => (
            <option key={c} value={c}>
              {c}
            </option>
          ))}
        </select>
        <label className="inline-flex items-center gap-1.5">
          <input
            type="checkbox"
            checked={activeOnly}
            onChange={(e) => {
              setPage(0);
              setActiveOnly(e.target.checked);
            }}
          />
          Active only
        </label>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 overflow-x-auto">
        <table className="w-full text-left">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
              <th className="py-2 pr-3">Principal</th>
              <th className="py-2 pr-3">Classification / Role</th>
              <th className="py-2 pr-3">Status</th>
              <th className="py-2 pr-3">Memberships / Roles / Risks</th>
              <th className="py-2 text-right">Inspect</th>
            </tr>
          </thead>
          <tbody>
            {!identities || identities.content.length === 0 ? (
              <tr>
                <td colSpan={5} className="py-6 text-center text-slate-500">
                  No identities match the active filters.
                </td>
              </tr>
            ) : (
              identities.content.map((id) => (
                <tr key={id.principalId} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                  <td className="py-2 pr-3">
                    <div className="font-semibold text-slate-900 dark:text-white">
                      #{id.principalId} · {id.displayName}
                    </div>
                    <div className="text-[11px] text-slate-500">{id.maskedEmail}</div>
                  </td>
                  <td className="py-2 pr-3">
                    <div>{id.classification}</div>
                    <div className="text-[11px] text-slate-500">{id.primaryRole}</div>
                  </td>
                  <td className="py-2 pr-3">{id.active && !id.deleted ? 'ACTIVE' : 'INACTIVE'}</td>
                  <td className="py-2 pr-3">
                    {id.companyMemberships} tenants · {id.activeRoleAssignments} roles · {id.openRiskFindings} risks
                  </td>
                  <td className="py-2 text-right">
                    <button
                      type="button"
                      onClick={() => void selectIdentity(id.principalId)}
                      className="rounded-lg border border-slate-200 px-2.5 py-1 text-[11px] font-semibold hover:bg-slate-50 dark:border-slate-700"
                    >
                      Explore
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
        {identities && identities.totalPages > 1 && (
          <div className="mt-3 flex justify-between text-slate-500">
            <span>
              Page {identities.page + 1} of {identities.totalPages}
            </span>
            <div className="flex gap-2">
              <button type="button" disabled={identities.first} onClick={() => setPage(Math.max(0, page - 1))} className="rounded border px-2 py-1 disabled:opacity-40">
                Previous
              </button>
              <button type="button" disabled={identities.last} onClick={() => setPage(page + 1)} className="rounded border px-2 py-1 disabled:opacity-40">
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      {selectedDetail && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5 space-y-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center justify-between border-b pb-3 dark:border-slate-800">
            <div className="flex items-center gap-2">
              <Users className="h-4 w-4 text-blue-600" />
              <h2 className="text-sm font-bold">
                #{selectedDetail.summary.principalId} · {selectedDetail.summary.displayName} ({selectedDetail.summary.maskedEmail})
              </h2>
            </div>
            <button type="button" onClick={() => setSelectedDetail(null)} className="rounded border px-2 py-1">
              Close
            </button>
          </div>
          <div className="grid gap-3 md:grid-cols-3">
            <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
              <h3 className="font-semibold">Company Memberships ({selectedDetail.memberships.length})</h3>
              <ul className="mt-1 space-y-1">
                {selectedDetail.memberships.map((m, i) => (
                  <li key={i}>
                    {m.companyName} — {m.companyRole} ({m.status})
                  </li>
                ))}
              </ul>
            </div>
            <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
              <h3 className="font-semibold">Direct &amp; Inherited Roles ({selectedDetail.roleAssignments.length})</h3>
              <ul className="mt-1 space-y-1">
                {selectedDetail.roleAssignments.slice(0, 6).map((r, i) => (
                  <li key={i}>
                    {r.canonicalRole} ({r.inherited ? `inherited from ${r.inheritedFrom}` : r.status})
                  </li>
                ))}
              </ul>
            </div>
            <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
              <h3 className="font-semibold">Temporal / PAM &amp; Risk</h3>
              <p className="mt-1">
                SoD conflicts: {selectedDetail.openSodConflicts} · Risk findings: {selectedDetail.openRiskFindings}
              </p>
              <p className="mt-1">
                Temporal/PAM records: {selectedDetail.temporalAndPrivilegedAccess.length}
              </p>
            </div>
          </div>
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-sm font-semibold">Identity-to-Identity Comparison</h2>
        <div className="flex flex-wrap gap-2">
          <input type="number" value={leftId} onChange={(e) => setLeftId(e.target.value)} className="w-32 rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
          <input type="number" value={rightId} onChange={(e) => setRightId(e.target.value)} className="w-32 rounded-lg border px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-800" />
          <button type="button" onClick={() => void compare(Number(leftId), Number(rightId))} className="rounded-lg bg-slate-900 px-3 py-1.5 font-semibold text-white dark:bg-blue-600">
            Compare Identities
          </button>
        </div>
        {comparison && (
          <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
            Shared roles: {comparison.sharedRoles.join(', ') || 'None'} · Only #{comparison.leftPrincipalId}:{' '}
            {comparison.onlyLeftRoles.join(', ') || 'None'} · Only #{comparison.rightPrincipalId}:{' '}
            {comparison.onlyRightRoles.join(', ') || 'None'}
          </div>
        )}
      </div>
    </section>
  );
};
