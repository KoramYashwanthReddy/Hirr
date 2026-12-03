import React, { useMemo, useState } from 'react';
import { CheckCircle2, PauseCircle, RefreshCw, AlertTriangle } from 'lucide-react';
import type { DomainAdapter } from '../../../types/enforcement.types';

interface DomainAdapterRegistryPanelProps {
  adapters: DomainAdapter[];
  busyAction: string | null;
  onValidate: (adapterId: string) => void;
  onSuspend: (adapterId: string, reason: string) => void;
}

export const DomainAdapterRegistryPanel: React.FC<DomainAdapterRegistryPanelProps> = ({
  adapters,
  busyAction,
  onValidate,
  onSuspend,
}) => {
  const [query, setQuery] = useState('');
  const [selected, setSelected] = useState<DomainAdapter | null>(null);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return adapters;
    return adapters.filter(
      (a) =>
        a.domainId.toLowerCase().includes(q) ||
        a.id.toLowerCase().includes(q) ||
        a.owningService.toLowerCase().includes(q),
    );
  }, [adapters, query]);

  return (
    <section aria-labelledby="adapter-registry-heading" className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 id="adapter-registry-heading" className="text-base font-bold font-display text-slate-900">
            Domain Authorization Adapter Registry
          </h2>
          <p className="text-xs text-slate-500">
            Registered bounded-context adapters, compatibility status, lifecycle state, and supported obligations.
          </p>
        </div>
        <input
          type="search"
          aria-label="Filter domain adapters"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Filter by domain or service..."
          className="rounded-xl border border-slate-200 px-3 py-1.5 text-xs text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-600"
        />
      </div>

      {filtered.length === 0 ? (
        <p className="rounded-xl border border-dashed border-slate-200 p-6 text-center text-xs text-slate-500">
          No domain adapters matched your filter.
        </p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase tracking-wider text-slate-600">
                <th className="px-3 py-2.5">Domain</th>
                <th className="px-3 py-2.5">Service</th>
                <th className="px-3 py-2.5">Version</th>
                <th className="px-3 py-2.5">Compatibility</th>
                <th className="px-3 py-2.5">Lifecycle</th>
                <th className="px-3 py-2.5">Obligations</th>
                <th className="px-3 py-2.5">Actions</th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((adapter) => (
                <tr key={adapter.id} className="border-b border-slate-100 hover:bg-slate-50/70">
                  <td className="px-3 py-2.5 font-semibold text-slate-900">
                    <button
                      type="button"
                      onClick={() => setSelected(adapter)}
                      className="text-left text-blue-700 hover:underline cursor-pointer"
                    >
                      {adapter.domainId}
                    </button>
                  </td>
                  <td className="px-3 py-2.5 font-mono text-slate-600">{adapter.owningService}</td>
                  <td className="px-3 py-2.5 font-mono">{adapter.adapterVersion}</td>
                  <td className="px-3 py-2.5">
                    {adapter.compatibilityStatus === 'COMPATIBLE' ? (
                      <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2 py-0.5 font-semibold text-emerald-800 border border-emerald-200">
                        <CheckCircle2 className="h-3 w-3" aria-hidden="true" />
                        COMPATIBLE
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1 rounded-full bg-rose-50 px-2 py-0.5 font-semibold text-rose-800 border border-rose-200">
                        <AlertTriangle className="h-3 w-3" aria-hidden="true" />
                        {adapter.compatibilityStatus}
                      </span>
                    )}
                  </td>
                  <td className="px-3 py-2.5 font-mono text-slate-700">{adapter.lifecycleState}</td>
                  <td className="px-3 py-2.5 text-slate-600">{adapter.supportedObligations.join(', ') || 'None'}</td>
                  <td className="px-3 py-2.5">
                    <div className="flex items-center gap-1.5">
                      <button
                        type="button"
                        disabled={busyAction === `validate:${adapter.id}`}
                        onClick={() => onValidate(adapter.id)}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2 py-1 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50 cursor-pointer"
                      >
                        <RefreshCw className="h-3 w-3" aria-hidden="true" />
                        Verify
                      </button>
                      <button
                        type="button"
                        disabled={busyAction === `suspend:${adapter.id}` || adapter.lifecycleState === 'SUSPENDED'}
                        onClick={() => onSuspend(adapter.id, 'Administrative review suspension')}
                        className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-2 py-1 font-semibold text-rose-800 hover:bg-rose-100 disabled:opacity-50 cursor-pointer"
                      >
                        <PauseCircle className="h-3 w-3" aria-hidden="true" />
                        Suspend
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {selected && (
        <div className="rounded-xl border border-slate-200 bg-slate-50 p-4 text-xs space-y-2">
          <div className="flex items-center justify-between">
            <span className="font-bold text-slate-900">{selected.id} ({selected.owningModule})</span>
            <button type="button" onClick={() => setSelected(null)} className="text-slate-500 hover:text-slate-900 cursor-pointer">
              Close
            </button>
          </div>
          <p><span className="font-semibold">Resources:</span> {selected.supportedResources.join(', ')}</p>
          <p><span className="font-semibold">Actions:</span> {selected.supportedActions.join(', ')}</p>
          <p><span className="font-semibold">Permissions:</span> {selected.supportedPermissions.join(', ')}</p>
          <p><span className="font-semibold">Required Context:</span> {selected.requiredContext.join(', ')}</p>
          <p><span className="font-semibold">Verification Status:</span> {selected.verificationStatus}</p>
        </div>
      )}
    </section>
  );
};
