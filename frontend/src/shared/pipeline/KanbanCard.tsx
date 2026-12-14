import React from 'react';
import { GripVertical, User, Building2, ArrowRight } from 'lucide-react';
import type { PipelineCard } from './pipeline.types';

interface Props {
  card: PipelineCard;
  busy: boolean;
  onSelect: (card: PipelineCard) => void;
  onMove: (itemId: number, targetStage: string) => void;
}

const priorityTone = (priority?: string) => {
  const p = (priority || '').toUpperCase();
  if (p === 'CRITICAL' || p === 'URGENT') return 'bg-rose-50 text-rose-700 border-rose-200';
  if (p === 'HIGH') return 'bg-amber-50 text-amber-700 border-amber-200';
  return 'bg-slate-100 text-slate-600 border-slate-200';
};

export const KanbanCard: React.FC<Props> = ({ card, busy, onSelect, onMove }) => {
  const canDrag = card.allowedNextStages.length > 0 && !busy;

  return (
    <article
      draggable={canDrag}
      onDragStart={(e) => {
        e.dataTransfer.setData('text/plain', String(card.id));
        e.dataTransfer.effectAllowed = 'move';
      }}
      className={`group rounded-xl border border-slate-200/90 bg-white p-3.5 shadow-xs transition-all hover:border-blue-300 hover:shadow-sm ${busy ? 'opacity-60' : ''}`}
    >
      <div className="flex items-start justify-between gap-2">
        <div className="flex items-center gap-1.5 min-w-0">
          {canDrag && <GripVertical className="w-3.5 h-3.5 text-slate-300 group-hover:text-slate-500 shrink-0 cursor-grab" />}
          {card.referenceCode && (
            <span className="font-mono text-[10px] font-semibold text-blue-700 bg-blue-50 border border-blue-100 px-1.5 py-0.5 rounded truncate">
              {card.referenceCode}
            </span>
          )}
        </div>
        {card.priority && (
          <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold border shrink-0 ${priorityTone(card.priority)}`}>
            {card.priority}
          </span>
        )}
      </div>

      <button
        type="button"
        onClick={() => onSelect(card)}
        className="mt-2 block w-full text-left cursor-pointer"
      >
        <h4 className="text-xs font-semibold text-slate-900 group-hover:text-blue-700 line-clamp-2">{card.title}</h4>
        {card.subtitle && <p className="text-[11px] text-slate-500 mt-0.5 truncate">{card.subtitle}</p>}
      </button>

      <div className="mt-2.5 flex flex-wrap items-center gap-2 text-[10px] text-slate-500">
        {card.tenantOrOrg && (
          <span className="inline-flex items-center gap-1 truncate max-w-[140px]">
            <Building2 className="w-3 h-3 shrink-0" /> {card.tenantOrOrg}
          </span>
        )}
        {card.assignee && (
          <span className="inline-flex items-center gap-1 truncate max-w-[140px]">
            <User className="w-3 h-3 shrink-0" /> {card.assignee}
          </span>
        )}
      </div>

      {card.allowedNextStages.length > 0 && (
        <div className="mt-3 pt-2.5 border-t border-slate-100 flex items-center gap-1.5">
          <ArrowRight className="w-3 h-3 text-slate-400 shrink-0" />
          <select
            aria-label={`Move ${card.title} to stage`}
            disabled={busy}
            value=""
            onChange={(e) => { if (e.target.value) onMove(card.id, e.target.value); }}
            className="w-full text-[11px] font-medium text-slate-700 bg-slate-50 border border-slate-200 rounded-lg px-2 py-1 focus:outline-none focus:border-blue-500 cursor-pointer"
          >
            <option value="">Move to stage...</option>
            {card.allowedNextStages.map((st) => (
              <option key={st} value={st}>{st.replace(/_/g, ' ')}</option>
            ))}
          </select>
        </div>
      )}
    </article>
  );
};
