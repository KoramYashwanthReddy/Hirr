import { useState, type FormEvent } from 'react';
import type { CacheInvalidationEvent, DistributedCacheMetrics, DistributedCachePolicy } from '../../types/distributed-cache.types';

interface Props {
  metrics: DistributedCacheMetrics;
  policies: DistributedCachePolicy[];
  invalidations: CacheInvalidationEvent[];
  busy: boolean;
  onEvict: (namespace: string, tenantId: string, reason: string) => Promise<void>;
  onRefresh: () => void;
}

export function CacheStatsCard({ metrics, policies, invalidations, busy, onEvict, onRefresh }: Props) {
  const [namespace, setNamespace] = useState('');
  const [tenantId, setTenantId] = useState('');
  const [reason, setReason] = useState('');
  const eligiblePolicies = policies.filter((policy) => policy.evictionEligible && policy.tenantIsolated);
  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!namespace || !tenantId.trim() || reason.trim().length < 5 || busy) return;
    await onEvict(namespace, tenantId.trim(), reason.trim());
  };

  const cards = [
    ['Requests', metrics.totalRequests], ['Hits', metrics.cacheHits],
    ['Misses', metrics.cacheMisses], ['Fallbacks', metrics.cacheFallbacks],
    ['Pending invalidations', metrics.pendingInvalidations], ['Failed invalidations', metrics.failedInvalidations],
  ] as const;
  return <div className="space-y-5">
    <div className="flex flex-wrap items-center justify-between gap-3">
      <div><h2 className="text-base font-semibold">Distributed cache status</h2>
        <p className="text-sm">{metrics.redisAvailable ? 'Redis available' : 'Redis unavailable'} · {metrics.connectionStatus} · Hit ratio {metrics.hitRatio.toFixed(1)}%</p>
      </div>
      <button type="button" onClick={onRefresh} className="rounded border border-slate-300 px-3 py-2 text-sm focus-visible:outline-2 focus-visible:outline-blue-600">Refresh</button>
    </div>
    <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
      {cards.map(([label, value]) => <div key={label} className="rounded-xl border border-slate-200 bg-white p-3 dark:border-slate-700 dark:bg-slate-900"><p className="text-xs text-slate-500">{label}</p><p className="text-xl font-semibold">{value.toLocaleString()}</p></div>)}
    </div>
    <section aria-label="Cache namespaces" className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-900">
      <h3 className="font-semibold">Registered namespaces ({policies.length})</h3>
      {policies.length === 0 ? <p className="mt-2 text-sm">No cache policies are registered.</p> : <ul className="mt-2 max-h-56 space-y-2 overflow-y-auto text-sm">
        {policies.map((policy) => <li key={policy.namespace} className="flex flex-wrap justify-between gap-2 border-b border-slate-100 pb-2 dark:border-slate-700"><span className="font-mono">{policy.namespace}</span><span>{policy.status} · TTL {policy.defaultTtlSeconds}s · {policy.tenantIsolated ? 'Company scoped' : 'Shared'}</span></li>)}
      </ul>}
    </section>
    <section aria-label="Targeted eviction" className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-900">
      <h3 className="font-semibold">Company scoped eviction</h3>
      <p className="text-xs text-slate-500">Select a registered namespace and company. This removes only that company’s matching keys.</p>
      <form onSubmit={(event) => void submit(event)} className="mt-3 flex flex-wrap items-end gap-2 text-sm">
        <label className="grid gap-1">Namespace<select required value={namespace} onChange={(event) => setNamespace(event.target.value)} className="rounded border p-2 dark:bg-slate-900"><option value="">Select namespace</option>{eligiblePolicies.map((policy) => <option key={policy.namespace} value={policy.namespace}>{policy.namespace}</option>)}</select></label>
        <label className="grid gap-1">Company ID<input required pattern="[A-Za-z0-9._-]+" maxLength={64} value={tenantId} onChange={(event) => setTenantId(event.target.value)} className="rounded border p-2 dark:bg-slate-900" /></label>
        <label className="grid gap-1">Reason<input required minLength={5} maxLength={200} value={reason} onChange={(event) => setReason(event.target.value)} className="rounded border p-2 dark:bg-slate-900" /></label>
        <button disabled={busy || !metrics.redisAvailable} className="rounded bg-blue-700 px-3 py-2 text-white disabled:opacity-50">{busy ? 'Evicting…' : 'Evict company keys'}</button>
      </form>
    </section>
    <section aria-label="Recent invalidations" className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-700 dark:bg-slate-900">
      <h3 className="font-semibold">Recent invalidations</h3>
      {invalidations.length === 0 ? <p className="mt-2 text-sm">No invalidations recorded.</p> : <ul className="mt-2 max-h-56 space-y-2 overflow-y-auto text-sm">
        {invalidations.map((event) => <li key={event.id} className="border-b border-slate-100 pb-2 dark:border-slate-700"><span className="font-medium">{event.status}</span> · {event.namespace} · {event.tenantId ?? 'platform'} · {event.createdAt}</li>)}
      </ul>}
    </section>
  </div>;
}
