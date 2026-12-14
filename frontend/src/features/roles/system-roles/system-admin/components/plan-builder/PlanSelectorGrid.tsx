import React from 'react';
import { Trash2, CheckCircle2 } from 'lucide-react';
import { PlanBuilderSummary, PlanStatusType } from '../../types/system-admin-plan-builder.types';

export interface PlanSelectorGridProps {
  plans: PlanBuilderSummary[];
  selectedPlanId?: number | null;
  onSelect: (planId: number) => void;
  onStatusChange: (planId: number, status: PlanStatusType) => void;
  onDelete: (planId: number) => void;
}

export const PlanSelectorGrid: React.FC<PlanSelectorGridProps> = ({
  plans,
  selectedPlanId,
  onSelect,
  onStatusChange,
  onDelete,
}) => {
  if (plans.length === 0) {
    return (
      <div className="p-8 rounded-2xl bg-white border border-slate-200 text-center text-xs text-slate-500">
        No subscription plans found for this audience. Click &ldquo;Create New Plan&rdquo; to author one.
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-3">
      {plans.map((p) => {
        const selected = p.id === selectedPlanId;
        return (
          <div
            key={p.id}
            onClick={() => onSelect(p.id)}
            role="button"
            tabIndex={0}
            onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); onSelect(p.id); } }}
            className={`p-4 rounded-2xl border text-left transition-all cursor-pointer flex flex-col justify-between ${
              selected
                ? 'bg-blue-50/50 border-blue-600 ring-2 ring-blue-600/15 shadow-xs'
                : 'bg-white border-slate-200/80 hover:border-blue-300'
            }`}
          >
            <div>
              <div className="flex items-start justify-between gap-2">
                <span className="px-2 py-0.5 rounded-md text-[10px] font-mono font-bold bg-slate-100 text-slate-700">
                  {p.audience === 'COMPANY' ? 'COMPANY' : 'CANDIDATE'}
                </span>
                <div className="flex items-center gap-1" onClick={(e) => e.stopPropagation()}>
                  <select
                    value={p.status}
                    aria-label={`Status for ${p.name}`}
                    onChange={(e) => onStatusChange(p.id, e.target.value as PlanStatusType)}
                    className={`px-1.5 py-0.5 rounded-full text-[10px] font-bold border cursor-pointer ${
                      p.status === 'ACTIVE'
                        ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                        : 'bg-slate-100 text-slate-600 border-slate-200'
                    }`}
                  >
                    <option value="ACTIVE">ACTIVE</option>
                    <option value="DRAFT">DRAFT</option>
                    <option value="ARCHIVED">ARCHIVED</option>
                  </select>
                  <button
                    type="button"
                    onClick={() => onDelete(p.id)}
                    title="Delete plan"
                    aria-label={`Delete ${p.name}`}
                    className="p-1 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 cursor-pointer"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
              <div className="mt-2.5 flex items-center gap-1.5">
                <h3 className="text-sm font-bold text-slate-900 truncate">{p.name}</h3>
                {selected && <CheckCircle2 className="w-4 h-4 text-blue-600 shrink-0" />}
              </div>
              <p className="text-[11px] font-mono text-slate-400 truncate">{p.code}</p>
              {p.description && <p className="text-[11px] text-slate-500 mt-1 line-clamp-2">{p.description}</p>}
            </div>

            <div className="mt-3 pt-2.5 border-t border-slate-100 space-y-1">
              <div className="flex items-baseline justify-between text-xs">
                <span className="font-mono font-bold text-slate-900">
                  {p.currency} {Number(p.price || 0).toLocaleString('en-IN')}
                  <span className="text-[10px] font-normal text-slate-400">/{(p.billingInterval || 'MONTHLY').toLowerCase()}</span>
                </span>
                <span className="text-[10px] font-mono text-slate-500">v{p.currentVersionNumber || 1}</span>
              </div>
              <div className="flex items-center justify-between text-[10px] text-slate-500 font-mono">
                <span>{p.featureCount ?? 0} feature(s)</span>
                <span>{p.trialPeriodDays ? `${p.trialPeriodDays}d trial` : 'No trial'}</span>
              </div>
            </div>
          </div>
        );
      })}
    </div>
  );
};
