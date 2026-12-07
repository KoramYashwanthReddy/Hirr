import { useCallback, useEffect, useState } from 'react';
import { getAuthorizationPerformance } from '../../api/authorization-performance.api';
import type { AuthorizationPerformanceSnapshot } from '../../types/authorization-performance.types';

export function AuthorizationPerformanceSection() {
  const [snapshot, setSnapshot] = useState<AuthorizationPerformanceSnapshot | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try { setSnapshot(await getAuthorizationPerformance()); }
    catch (failure) { setError(failure instanceof Error ? failure.message : 'Telemetry unavailable.'); }
    finally { setLoading(false); }
  }, []);
  useEffect(() => { void refresh(); }, [refresh]);

  return <section aria-labelledby="authz-performance-title" className="rounded-2xl border border-slate-200 bg-white p-6 space-y-4">
    <div className="flex items-start justify-between gap-4">
      <div>
        <h2 id="authz-performance-title" className="text-base font-bold text-slate-900">Authorization performance</h2>
        <p className="text-xs text-slate-500">Measured canonical policy decisions on this application instance since startup.</p>
      </div>
      <button type="button" onClick={() => void refresh()} disabled={loading} className="rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 focus-visible:outline-2 focus-visible:outline-blue-600 disabled:opacity-50">Refresh</button>
    </div>
    {loading && <p role="status" className="text-sm text-slate-600">Loading authorization telemetry…</p>}
    {error && <p role="alert" className="text-sm text-rose-700">{error}</p>}
    {!loading && !error && snapshot && <>
      <div className="grid gap-3 sm:grid-cols-3">
        <Metric label="Decisions" value={snapshot.decisions.toLocaleString()} />
        <Metric label="Active evaluations" value={snapshot.activeEvaluations.toLocaleString()} />
        <Metric label="Mean latency" value={snapshot.decisions ? `${snapshot.meanMs.toFixed(1)} ms` : 'No data'} />
      </div>
      {snapshot.outcomes.length === 0 ? <p className="text-sm text-slate-600">No canonical policy decisions recorded yet.</p> :
        <div className="overflow-x-auto"><table className="min-w-full text-left text-sm">
          <caption className="sr-only">Latency by authorization outcome</caption>
          <thead><tr className="border-b border-slate-200 text-slate-600"><th scope="col" className="py-2">Outcome</th><th scope="col">Count</th><th scope="col">P50</th><th scope="col">P95</th><th scope="col">P99</th></tr></thead>
          <tbody>{snapshot.outcomes.map(row => <tr key={row.outcome} className="border-b border-slate-100 text-slate-800"><th scope="row" className="py-2 font-medium">{row.outcome}</th><td>{row.count}</td><td>{row.p50Ms.toFixed(1)} ms</td><td>{row.p95Ms.toFixed(1)} ms</td><td>{row.p99Ms.toFixed(1)} ms</td></tr>)}</tbody>
        </table></div>}
      <p className="text-xs text-slate-500">Captured {new Date(snapshot.capturedAt).toLocaleString()}. Per-outcome percentiles; this instance only.</p>
    </>}
  </section>;
}

function Metric({ label, value }: { label: string; value: string }) {
  return <div className="rounded-xl bg-slate-50 p-4"><p className="text-xs text-slate-600">{label}</p><p className="mt-1 text-lg font-bold text-slate-900">{value}</p></div>;
}
