import React, { useState } from 'react';
import { RefreshCw, ShieldAlert } from 'lucide-react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { useVerificationFoundation } from '../../../system-admin/hooks/useVerificationFoundation';
import type { VerificationCheck } from '../../../system-admin/types/verification-foundation.types';

function exportChecks(checks: VerificationCheck[]) {
  const cell = (value: string) => {
    const guarded = /^[=+\-@\t\r]/.test(value) ? "'" + value : value;
    return '"' + guarded.replaceAll('"', '""') + '"';
  };
  const csv = ['checkId,category,status,evidence', ...checks.map((check) =>
    [check.checkId, check.category, check.status, check.evidence].map(cell).join(','))].join('\r\n');
  const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = 'iam-readiness-assessment.csv';
  link.click();
  URL.revokeObjectURL(url);
}

export const SystemAdminVerificationFoundationPage: React.FC = () => {
  const { summary, history, loading, error, refresh, assess } = useVerificationFoundation();
  const [category, setCategory] = useState('ALL');
  const categories = [...new Set(summary?.checks.map((check) => check.category) ?? [])].sort();
  const visibleChecks = summary?.checks.filter((check) => category === 'ALL' || check.category === category) ?? [];
  const blocked = summary?.checks.filter((check) => check.status === 'BLOCKED').length ?? 0;
  const unverified = summary?.checks.filter((check) => check.status === 'UNVERIFIED').length ?? 0;

  return <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Verification Foundation">
    <main className={systemAdminStyles.main}>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div><h1 className="text-xl font-bold font-space-grotesk text-slate-900">Enterprise IAM readiness assessment</h1>
          <p className="mt-1 text-sm text-slate-600">Configuration-only assessment. Recording a snapshot does not run verification or approve production activation.</p></div>
        <div className="flex gap-2">
          <button type="button" onClick={() => void refresh()} disabled={loading} className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold text-slate-700 focus-visible:outline focus-visible:outline-2 focus-visible:outline-blue-600 disabled:opacity-50"><RefreshCw size={14} />Refresh</button>
          <button type="button" onClick={() => void assess()} disabled={loading} className="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-3 py-2 text-xs font-semibold text-white focus-visible:outline focus-visible:outline-2 focus-visible:outline-blue-600 disabled:opacity-50"><ShieldAlert size={14} />Record assessment</button>
        </div>
      </div>
      {loading && !summary && <p role="status" className="mt-4 text-sm text-slate-600">Loading readiness assessment…</p>}
      {error && <div role="alert" className="mt-4 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">{error}</div>}
      <section aria-labelledby="verification-status" className="mt-6 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div><h2 id="verification-status" className="font-semibold text-slate-900">Current assessment</h2>
            <p className="mt-1 text-sm text-slate-600">{summary ? summary.profile + ' · ' + new Date(summary.assessedAt).toLocaleString() : 'No assessment available'}</p></div>
          <span className="rounded-full bg-amber-100 px-3 py-1 text-xs font-bold text-amber-800">{summary?.overallStatus ?? 'UNVERIFIED'}</span>
        </div>
        {summary && <>
          <div className="mt-4 grid gap-3 sm:grid-cols-3" aria-label="Readiness check counts">
            <div className="rounded-lg bg-slate-50 p-3">Total checks: {summary.checks.length}</div>
            <div className="rounded-lg bg-slate-50 p-3">Blocked: {blocked}</div>
            <div className="rounded-lg bg-slate-50 p-3">Unverified: {unverified}</div>
          </div>
          <div className="mt-4 flex flex-wrap items-end gap-3">
            <label className="text-sm font-medium text-slate-700">Filter category
              <select value={category} onChange={(event) => setCategory(event.target.value)} className="mt-1 block rounded-lg border border-slate-300 bg-white px-3 py-2 focus-visible:outline focus-visible:outline-2 focus-visible:outline-blue-600">
                <option value="ALL">All categories</option>{categories.map((value) => <option key={value} value={value}>{value}</option>)}
              </select>
            </label>
            <button type="button" onClick={() => exportChecks(visibleChecks)} disabled={visibleChecks.length === 0} className="rounded-lg border border-slate-300 px-3 py-2 text-sm font-medium text-slate-700 focus-visible:outline focus-visible:outline-2 focus-visible:outline-blue-600 disabled:opacity-50">Export visible CSV</button>
          </div>
          <div className="mt-4 overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr className="border-b text-xs text-slate-500"><th className="py-2 pr-3">Check</th><th className="py-2 pr-3">Category</th><th className="py-2 pr-3">Status</th><th className="py-2">Evidence gap</th></tr></thead><tbody>
            {visibleChecks.map((check) => <tr key={check.checkId} className="border-b last:border-0"><td className="py-2 pr-3 font-medium">{check.checkId}</td><td className="py-2 pr-3">{check.category}</td><td className="py-2 pr-3">{check.status}</td><td className="py-2">{check.evidence}</td></tr>)}
          </tbody></table>{visibleChecks.length === 0 && <p className="py-3 text-sm text-slate-600">No checks in this category.</p>}</div>
        </>}
      </section>
      <section aria-labelledby="verification-history" className="mt-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 id="verification-history" className="font-semibold text-slate-900">Recorded assessment history</h2>
        {history.length === 0 ? <p className="mt-3 text-sm text-slate-600">No assessment snapshots have been recorded.</p> :
          <ul className="mt-3 space-y-2 text-sm text-slate-700">{history.map((run) => <li key={run.runId} className="rounded-lg border border-slate-200 p-3">
            <details><summary className="cursor-pointer font-semibold focus-visible:outline focus-visible:outline-2 focus-visible:outline-blue-600">{run.environmentId === 'local-safe-assessment' ? 'LEGACY SNAPSHOT — REASSESS' : run.status} · {new Date(run.completedAt).toLocaleString()} · {run.triggeredBy}</summary>
              <p className="mt-2 text-xs text-slate-600">{run.summary}</p><p className="mt-1 text-xs text-slate-600">{run.runId} · {run.environmentId}</p>
              <ul className="mt-2 list-disc pl-5 text-xs">{run.checks.map((check) => <li key={check.checkId}>{check.checkId}: {check.status}</li>)}</ul>
            </details>
          </li>)}</ul>}
      </section>
      <SystemAdminFooterSection />
    </main>
  </AdminConsoleLayout>;
};
