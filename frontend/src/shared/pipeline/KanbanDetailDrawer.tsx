import React, { useState } from 'react';
import { X, ArrowRight } from 'lucide-react';
import type { PipelineCard } from './pipeline.types';

interface Props {
  card: PipelineCard | null;
  busy: boolean;
  onClose: () => void;
  onMove: (itemId: number, targetStage: string, notes?: string) => Promise<boolean>;
}

export const KanbanDetailDrawer: React.FC<Props> = ({ card, busy, onClose, onMove }) => {
  const [notes, setNotes] = useState('');

  if (!card) return null;

  const handleTransition = async (stage: string) => {
    const ok = await onMove(card.id, stage, notes.trim() || undefined);
    if (ok) {
      setNotes('');
      onClose();
    }
  };

  return (
    <div className="fixed inset-0 z-[100] flex justify-end bg-slate-900/45 backdrop-blur-[1px]">
      <div className="w-full max-w-md bg-white h-full shadow-2xl border-l border-slate-200 flex flex-col">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div>
            <span className="text-[10px] font-semibold uppercase tracking-wider text-blue-600">{card.referenceCode || `#${card.id}`}</span>
            <h3 className="text-sm font-semibold text-slate-900 mt-0.5">{card.title}</h3>
          </div>
          <button type="button" onClick={onClose} aria-label="Close card details" className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-6 space-y-5 text-xs">
          {card.subtitle && <p className="text-slate-600">{card.subtitle}</p>}

          <dl className="grid grid-cols-2 gap-3 p-4 rounded-xl bg-slate-50 border border-slate-200/80">
            <div><dt className="text-[10px] uppercase text-slate-400 font-semibold">Current Stage</dt><dd className="font-semibold text-slate-900 mt-0.5">{card.stageKey.replace(/_/g, ' ')}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-semibold">Priority</dt><dd className="font-semibold text-slate-900 mt-0.5">{card.priority || '—'}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-semibold">Tenant / Org</dt><dd className="text-slate-700 mt-0.5">{card.tenantOrOrg || '—'}</dd></div>
            <div><dt className="text-[10px] uppercase text-slate-400 font-semibold">Assignee</dt><dd className="text-slate-700 mt-0.5">{card.assignee || 'Unassigned'}</dd></div>
            {card.metadata && Object.entries(card.metadata).map(([k, v]) => (
              <div key={k}><dt className="text-[10px] uppercase text-slate-400 font-semibold">{k}</dt><dd className="text-slate-700 mt-0.5">{v}</dd></div>
            ))}
          </dl>

          {card.allowedNextStages.length > 0 && (
            <div className="space-y-3">
              <div>
                <label className="block font-medium text-slate-600 mb-1">Transition Notes (optional)</label>
                <textarea rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} placeholder="Audit note for stage change..." className="w-full rounded-xl border border-slate-200 px-3 py-2 bg-slate-50 focus:bg-white" />
              </div>
              <div>
                <div className="font-medium text-slate-600 mb-2">Authorized Stage Transitions</div>
                <div className="flex flex-wrap gap-2">
                  {card.allowedNextStages.map((stage) => (
                    <button
                      key={stage}
                      type="button"
                      disabled={busy}
                      onClick={() => { void handleTransition(stage); }}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-blue-200 bg-blue-50 text-blue-700 font-medium hover:bg-blue-100 disabled:opacity-50 cursor-pointer"
                    >
                      <ArrowRight className="w-3.5 h-3.5" /> {stage.replace(/_/g, ' ')}
                    </button>
                  ))}
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
