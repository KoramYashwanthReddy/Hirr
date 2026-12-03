import React from 'react';
import {
  GitBranch,
  CheckCircle,
  ToggleLeft,
  ToggleRight,
  Plus,
  Tag,
  ArrowRight,
} from 'lucide-react';
import { TriageRule } from '../../types/system-admin-support.types';

export interface SupportTriageTabProps {
  rules: TriageRule[];
  onToggleRule: (id: string) => void;
}

export const SupportTriageTab: React.FC<SupportTriageTabProps> = ({
  rules,
  onToggleRule,
}) => {
  return (
    <div className="space-y-6">
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h2 className="text-sm font-bold text-slate-900 flex items-center gap-2">
            <GitBranch className="w-4 h-4 text-blue-600" />
            <span>Automated Triage & Routing Engine</span>
          </h2>
          <p className="text-xs text-slate-500 mt-1">
            Rules are evaluated sequentially on every inbound ticket. High-priority matching rules take immediate routing action.
          </p>
        </div>

        <span className="px-3 py-1.5 rounded-xl bg-blue-50 text-blue-700 border border-blue-200 text-xs font-mono font-bold shrink-0">
          Rule Evaluator Engine: Active
        </span>
      </div>

      {rules.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-12 text-center shadow-xs">
          <div className="w-12 h-12 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center mx-auto mb-3">
            <GitBranch className="w-6 h-6" />
          </div>
          <h3 className="text-sm font-bold text-slate-900">No Custom Triage Rules Active</h3>
          <p className="text-xs text-slate-500 mt-1 max-w-md mx-auto">
            Inbound tickets are dynamically routed through the default platform triage and queue assignment matrix.
          </p>
        </div>
      ) : (
        <div className="bg-white rounded-2xl border border-slate-200 shadow-xs divide-y divide-slate-100 overflow-hidden">
          {rules.map((rule) => (
            <div
              key={rule.id}
              className={`p-5 transition-all flex flex-col md:flex-row md:items-center justify-between gap-4 ${
                rule.isEnabled ? 'bg-white' : 'bg-slate-50/60 opacity-70'
              }`}
            >
              <div className="space-y-2 flex-1 min-w-0">
                <div className="flex items-center gap-2.5 flex-wrap">
                  <span className="w-6 h-6 rounded-lg bg-slate-100 font-mono font-bold text-xs text-slate-700 flex items-center justify-center shrink-0">
                    #{rule.executionOrder}
                  </span>
                  <h3 className="text-sm font-bold text-slate-900 truncate">
                    {rule.name}
                  </h3>
                  <span
                    className={`px-2 py-0.5 rounded-full text-[10px] font-mono font-bold border ${
                      rule.isEnabled
                        ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                        : 'bg-slate-100 text-slate-500 border-slate-200'
                    }`}
                  >
                    {rule.isEnabled ? 'ACTIVE' : 'DISABLED'}
                  </span>
                </div>

                <div className="p-2.5 rounded-xl bg-slate-900 text-slate-100 font-mono text-[11px] overflow-x-auto">
                  <span className="text-amber-400 font-semibold">IF: </span>
                  <span>{rule.conditionCriteria}</span>
                </div>

                <div className="flex items-center gap-4 text-xs text-slate-600 flex-wrap">
                  <span className="flex items-center gap-1">
                    <ArrowRight className="w-3.5 h-3.5 text-blue-600" />
                    Route to: <strong className="text-slate-800">{rule.actionRouting.targetTeam}</strong> ({rule.actionRouting.targetTier.replace(/_/g, ' ')})
                  </span>

                  <span>
                    Priority: <strong className="text-slate-800">{rule.actionRouting.autoAssignPriority}</strong>
                  </span>

                  <div className="flex items-center gap-1">
                    <Tag className="w-3 h-3 text-slate-400" />
                    {rule.actionRouting.autoTags.map((tag, idx) => (
                      <span key={idx} className="px-1.5 py-0.2 rounded bg-slate-100 text-[10px] font-mono text-slate-600">
                        {tag}
                      </span>
                    ))}
                  </div>
                </div>
              </div>

              <div className="flex items-center gap-4 shrink-0 justify-between md:justify-end border-t md:border-t-0 pt-3 md:pt-0 border-slate-100">
                <div className="text-right">
                  <div className="text-xs font-mono font-bold text-slate-800">
                    {rule.matchedCount30d} matches
                  </div>
                  <div className="text-[10px] text-slate-400">Past 30 days</div>
                </div>

                <button
                  type="button"
                  onClick={() => onToggleRule(rule.id)}
                  className="p-1 rounded-lg text-slate-600 hover:text-blue-600 transition-colors cursor-pointer"
                  title={rule.isEnabled ? 'Disable Rule' : 'Enable Rule'}
                >
                  {rule.isEnabled ? (
                    <ToggleRight className="w-7 h-7 text-blue-600" />
                  ) : (
                    <ToggleLeft className="w-7 h-7 text-slate-400" />
                  )}
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
