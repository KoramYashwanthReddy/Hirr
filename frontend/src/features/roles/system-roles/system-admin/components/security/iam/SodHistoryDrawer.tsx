import React from 'react';
import { X } from 'lucide-react';
import type { SodHistoryEntry } from '../../../types/sod-governance.types';

interface Props {
  selectedRequestId: number | null;
  entries: SodHistoryEntry[] | null;
  onClose: () => void;
}

export const SodHistoryDrawer: React.FC<Props> = ({ selectedRequestId, entries, onClose }) => {
  if (!entries || selectedRequestId === null) return null;

  return (
    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs text-xs space-y-3">
      <div className="flex items-center justify-between">
        <h3 className="text-sm font-semibold text-slate-900">SoD Governance Audit History (#{selectedRequestId})</h3>
        <button type="button" onClick={onClose} aria-label="Close history" className="rounded-lg p-1 text-slate-500 hover:bg-slate-100"><X size={14} /></button>
      </div>
      {entries.length === 0 ? (
        <p className="text-slate-500">No governance history recorded.</p>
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
  );
};
