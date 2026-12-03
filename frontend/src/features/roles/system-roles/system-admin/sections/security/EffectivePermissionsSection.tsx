import React, { useState } from 'react';
import { Download, ShieldCheck } from 'lucide-react';
import { iamExplorerApi } from '../../api/iam-explorer.api';
import { useEffectivePermissions } from '../../hooks/useEffectivePermissions';
import type { EffectiveDecisionState } from '../../types/iam-explorer.types';

interface Props {
  activeRole: string;
}

function stateBadge(state: EffectiveDecisionState): string {
  switch (state) {
    case 'ALLOW':
      return 'bg-emerald-100 text-emerald-800';
    case 'DENY':
      return 'bg-rose-100 text-rose-800';
    case 'CONDITIONAL':
      return 'bg-amber-100 text-amber-800';
    case 'UNRESOLVED':
      return 'bg-purple-100 text-purple-800';
    default:
      return 'bg-slate-100 text-slate-600';
  }
}

export const EffectivePermissionsSection: React.FC<Props> = () => {
  const { analysis, simulation, loading, error, analyze, simulate } = useEffectivePermissions();
  const [principalId, setPrincipalId] = useState('1');
  const [simPerm, setSimPerm] = useState('');

  const handleExport = async () => {
    const csv = await iamExplorerApi.exportEffectiveAccessCsv(Number(principalId));
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `effective-access-${principalId}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <section aria-labelledby="effective-permissions-heading" className="space-y-5 text-xs">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="effective-permissions-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Effective Permissions Analysis
          </h1>
          <p className="mt-1 text-slate-500">
            Canonical effective resolution, inheritance paths, explicit-deny explanations, and access simulation (Module 53)
          </p>
        </div>
        {analysis && (
          <button
            type="button"
            onClick={() => void handleExport()}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-2 font-semibold dark:border-slate-700 dark:bg-slate-900"
          >
            <Download className="h-3.5 w-3.5" />
            Export CSV
          </button>
        )}
      </div>

      <div className="flex flex-wrap items-center gap-2 rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
        <input
          type="number"
          value={principalId}
          onChange={(e) => setPrincipalId(e.target.value)}
          placeholder="Principal ID"
          aria-label="Principal ID"
          className="w-40 rounded-xl border border-slate-200 px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800"
        />
        <button
          type="button"
          disabled={loading}
          onClick={() => void analyze(Number(principalId))}
          className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 px-3.5 py-1.5 font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
        >
          <ShieldCheck className="h-3.5 w-3.5" />
          {loading ? 'Analyzing...' : 'Analyze Effective Access'}
        </button>
      </div>

      {error && <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-rose-800">{error}</div>}

      {analysis && (
        <>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-3 dark:border-slate-800 dark:bg-slate-900">
              <span className="text-slate-500">Resolution Status</span>
              <p className="mt-1 font-bold text-slate-900 dark:text-white">{analysis.resolutionStatus}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-3 dark:border-slate-800 dark:bg-slate-900">
              <span className="text-slate-500">Policy &amp; Revision</span>
              <p className="mt-1 font-bold">
                {analysis.policyVersion} · {analysis.authorizationRevision}
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-3 dark:border-slate-800 dark:bg-slate-900">
              <span className="text-slate-500">Evidence Completeness</span>
              <p className="mt-1 font-bold text-amber-700">{analysis.evidenceCompleteness}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-3 dark:border-slate-800 dark:bg-slate-900">
              <span className="text-slate-500">Evaluated Permissions</span>
              <p className="mt-1 font-bold">{analysis.entries.length}</p>
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 overflow-x-auto">
            <table className="w-full text-left">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800">
                  <th className="py-2 pr-3">Permission</th>
                  <th className="py-2 pr-3">Domain</th>
                  <th className="py-2 pr-3">Decision State</th>
                  <th className="py-2 pr-3">Path / Source</th>
                  <th className="py-2">Explanation</th>
                </tr>
              </thead>
              <tbody>
                {analysis.entries.slice(0, 50).map((e) => (
                  <tr key={e.permissionKey} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                    <td className="py-2 pr-3 font-mono font-semibold">{e.permissionKey}</td>
                    <td className="py-2 pr-3">{e.domain}</td>
                    <td className="py-2 pr-3">
                      <span className={`inline-flex rounded-full px-2 py-0.5 text-[10px] font-bold ${stateBadge(e.decisionState)}`}>
                        {e.decisionState}
                      </span>
                    </td>
                    <td className="py-2 pr-3">{e.inheritancePath.join(' → ') || e.sourceReference || '—'}</td>
                    <td className="py-2 text-slate-600 dark:text-slate-300">{e.explanation}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2.5 dark:border-slate-800 dark:bg-slate-900">
            <h2 className="text-sm font-semibold">Current vs. Proposed Access Simulation</h2>
            <div className="flex flex-wrap gap-2">
              <input
                value={simPerm}
                onChange={(e) => setSimPerm(e.target.value)}
                placeholder="Permission key to simulate (e.g. support.ticket.read)"
                className="min-w-[260px] flex-1 rounded-lg border border-slate-200 px-3 py-1.5 dark:border-slate-700 dark:bg-slate-800"
              />
              <button
                type="button"
                onClick={() => void simulate(Number(principalId), simPerm ? [simPerm] : [])}
                className="rounded-lg bg-slate-900 px-3 py-1.5 font-semibold text-white dark:bg-blue-600"
              >
                Simulate
              </button>
            </div>
            {simulation && (
              <div className="rounded-xl bg-slate-50 p-3 dark:bg-slate-800/60">
                Newly granted: {simulation.newlyGrantedKeys.join(', ') || 'None'} · Blocked/Denied:{' '}
                {simulation.blockedOrDeniedKeys.join(', ') || 'None'}
              </div>
            )}
          </div>
        </>
      )}
    </section>
  );
};
