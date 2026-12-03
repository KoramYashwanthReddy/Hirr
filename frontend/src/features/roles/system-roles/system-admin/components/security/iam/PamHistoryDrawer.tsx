import React from 'react';
import { X } from 'lucide-react';
import type { PamDecision, PamHistoryEntry } from '../../../types/privileged-access.types';

interface Props {
  selectedSessionId: number | null;
  entries: PamHistoryEntry[] | null;
  decision: PamDecision | null;
  onCloseHistory: () => void;
}

export const PamHistoryDrawer: React.FC<Props> = ({
  selectedSessionId, entries, decision, onCloseHistory,
}) => (
  <div className="space-y-4">
    {decision && (
      <section className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs text-xs space-y-1.5">
        <div className="flex items-center justify-between">
          <h3 className="font-semibold text-slate-900">Privileged Decision Evaluation (#{decision.sessionId})</h3>
          <span className={`rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${decision.allowed ? 'bg-emerald-100 text-emerald-800' : 'bg-red-100 text-red-800'}`}>
            {decision.allowed ? 'ALLOW' : 'DENY'} · {decision.reasonCode}
          </span>
        </div>
        <p className="text-slate-600">{decision.detail}</p>
        <p className="font-mono text-[11px] text-slate-500">Evaluated UTC: {decision.evaluatedAtUtc}</p>
        {decision.blockers.length > 0 && (
          <p className="font-mono text-[11px] text-red-700">Blockers: {decision.blockers.join(', ')}</p>
        )}
      </section>
    )}

    {entries && selectedSessionId !== null && (
      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs text-xs space-y-3">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-semibold text-slate-900">Privileged Activity Timeline (#{selectedSessionId})</h3>
          <button type="button" onClick={onCloseHistory} aria-label="Close timeline" className="rounded-lg p-1 text-slate-500 hover:bg-slate-100"><X size={14} /></button>
        </div>
        {entries.length === 0 ? (
          <p className="text-slate-500">No privileged activity recorded.</p>
        ) : (
          <ol className="space-y-2 border-l-2 border-slate-200 pl-4">
            {entries.map((e) => (
              <li key={e.id} className="space-y-0.5">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="font-semibold text-slate-900">{e.eventType}</span>
                  <span className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-[10px]">{e.previousStatus ?? 'NONE'} -&gt; {e.newStatus}</span>
                  <span className="text-[11px] text-slate-500">by {e.actorUsername} · rev {e.securityRevision}</span>
                </div>
                <p className="text-slate-700">{e.details}</p>
                <p className="font-mono text-[10px] text-slate-400">{e.createdAt}</p>
              </li>
            ))}
          </ol>
        )}
      </section>
    )}
  </div>
);
