import React from 'react';
import { X } from 'lucide-react';
import type { TemporalAccessHistoryEntry, TemporalDecisionResult } from '../../../types/temporal-access.types';

interface Props {
  selectedId: number | null;
  entries: TemporalAccessHistoryEntry[] | null;
  decision: TemporalDecisionResult | null;
  onCloseHistory: () => void;
}

export const TemporalAccessHistoryDrawer: React.FC<Props> = ({
  selectedId, entries, decision, onCloseHistory,
}) => (
  <div className="space-y-4">
    {decision && (
      <section className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs text-xs space-y-1.5">
        <div className="flex items-center justify-between">
          <h3 className="font-semibold text-slate-900">Decision-Time Evaluation (#{decision.temporalAccessId})</h3>
          <span className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${decision.allowed ? 'bg-emerald-100 text-emerald-800' : 'bg-red-100 text-red-800'}`}>
            {decision.allowed ? 'ALLOW' : 'DENY'} · {decision.reasonCode}
          </span>
        </div>
        <p className="text-slate-600">{decision.detail}</p>
        <p className="font-mono text-[11px] text-slate-500">Evaluated UTC: {decision.evaluatedAtUtc} · Window: [{decision.effectiveFromUtc}, {decision.expiresAtUtc})</p>
        {decision.blockers.length > 0 && (
          <p className="text-red-700 font-mono text-[11px]">Blockers: {decision.blockers.join(', ')}</p>
        )}
      </section>
    )}

    {entries && selectedId !== null && (
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs text-xs space-y-3">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-semibold text-slate-900">Lifecycle Timeline &amp; Audit History (#{selectedId})</h3>
          <button type="button" onClick={onCloseHistory} aria-label="Close timeline" className="rounded-lg p-1 text-slate-500 hover:bg-slate-100"><X size={14} /></button>
        </div>
        {entries.length === 0 ? (
          <p className="text-slate-500">No lifecycle history recorded.</p>
        ) : (
          <ol className="space-y-2 border-l-2 border-slate-200 pl-4">
            {entries.map((entry) => (
              <li key={entry.id} className="space-y-0.5">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="font-semibold text-slate-900">{entry.eventType}</span>
                  <span className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-[10px]">{entry.previousStatus ?? 'NONE'} -&gt; {entry.newStatus}</span>
                  <span className="text-[11px] text-slate-500">by {entry.actorUsername} · rev {entry.securityRevision}</span>
                </div>
                <p className="text-slate-700">{entry.details}</p>
                <p className="font-mono text-[10px] text-slate-400">{entry.createdAt} ({new Date(entry.createdAt).toLocaleString()})</p>
              </li>
            ))}
          </ol>
        )}
      </section>
    )}
  </div>
);
