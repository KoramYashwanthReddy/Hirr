import React, { useState } from 'react';
import { Bot, Search, Plus, CheckCircle2, XCircle, Trash2, Zap } from 'lucide-react';
import { AutomationRuleItem } from '../../../types/system-admin-automations.types';

interface Props {
  rules: AutomationRuleItem[];
  loading: boolean;
  search: string;
  onSearchChange: (v: string) => void;
  status: string;
  onStatusChange: (v: string) => void;
  onToggle: (id: number) => Promise<boolean>;
  onDelete: (id: number) => Promise<boolean>;
  onOpenCreate: () => void;
  onRefresh: () => void;
}

export const AutomationRulesTable: React.FC<Props> = ({
  rules,
  loading,
  search,
  onSearchChange,
  status,
  onStatusChange,
  onToggle,
  onDelete,
  onOpenCreate,
}) => {
  const [actingId, setActingId] = useState<number | null>(null);

  const handleToggle = async (id: number) => {
    setActingId(id);
    try {
      await onToggle(id);
    } finally {
      setActingId(null);
    }
  };

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
      {/* Table Toolbar */}
      <div className="p-5 border-b border-slate-100 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="flex flex-1 items-center gap-3">
          <div className="relative flex-1 max-w-sm">
            <Search className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => onSearchChange(e.target.value)}
              placeholder="Search rules by name, code, trigger..."
              className="w-full pl-9 pr-3 py-1.5 text-xs rounded-xl border border-slate-200 bg-slate-50 focus:bg-white focus:outline-none"
            />
          </div>
          <select
            value={status}
            onChange={(e) => onStatusChange(e.target.value)}
            className="py-1.5 px-3 text-xs rounded-xl border border-slate-200 bg-slate-50 text-slate-700 focus:outline-none"
          >
            <option value="ALL">All States</option>
            <option value="ACTIVE">Active Only</option>
            <option value="PAUSED">Paused Only</option>
          </select>
        </div>

        <button
          type="button"
          onClick={onOpenCreate}
          className="px-4 py-2 text-xs font-semibold rounded-xl bg-blue-600 hover:bg-blue-700 text-white shadow-xs inline-flex items-center gap-1.5 cursor-pointer transition-colors"
        >
          <Plus className="w-4 h-4" />
          Create Rule
        </button>
      </div>

      {loading ? (
        <div className="p-12 text-center text-slate-400">
          <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
          <span className="text-xs">Loading automation rules catalog...</span>
        </div>
      ) : rules.length === 0 ? (
        <div className="py-16 text-center text-slate-400 text-xs">
          <Bot className="w-10 h-10 text-slate-300 mx-auto mb-3" />
          <p className="font-semibold text-slate-700">No automation rules found.</p>
          <p className="text-slate-400 mt-1">Configure event triggers and automated actions to streamline platform operations.</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 bg-slate-50/70 text-slate-500 uppercase text-[10px] font-bold tracking-wider">
                <th className="py-3 px-4">Rule Code</th>
                <th className="py-3 px-4">Rule Name &amp; Description</th>
                <th className="py-3 px-4">Event Trigger</th>
                <th className="py-3 px-4">Action Type</th>
                <th className="py-3 px-4">Priority</th>
                <th className="py-3 px-4">Executions</th>
                <th className="py-3 px-4 text-center">Status</th>
                <th className="py-3 px-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {rules.map((r) => (
                <tr key={r.id} className="hover:bg-slate-50/70 transition-colors">
                  <td className="py-3.5 px-4 font-mono font-bold text-slate-900">
                    {r.ruleCode || `R-${r.id}`}
                  </td>
                  <td className="py-3.5 px-4">
                    <div className="font-semibold text-slate-900">{r.name}</div>
                    {r.description && <div className="text-[11px] text-slate-400 mt-0.5 line-clamp-1">{r.description}</div>}
                  </td>
                  <td className="py-3.5 px-4">
                    <span className="inline-flex items-center gap-1 font-mono text-[11px] font-bold text-blue-700 bg-blue-50 px-2 py-0.5 rounded-md border border-blue-200">
                      <Zap className="w-3 h-3" />
                      {r.eventType || r.triggerEvent || 'DOMAIN_EVENT'}
                    </span>
                  </td>
                  <td className="py-3.5 px-4">
                    <span className="font-mono text-[11px] font-semibold text-slate-700 bg-slate-100 px-2 py-0.5 rounded-md">
                      {r.actionType}
                    </span>
                  </td>
                  <td className="py-3.5 px-4 font-mono font-bold text-slate-600">
                    P{r.priority ?? 0}
                  </td>
                  <td className="py-3.5 px-4 font-mono text-slate-800">
                    <span className="font-bold">{r.executions ?? 0}</span> runs
                  </td>
                  <td className="py-3.5 px-4 text-center">
                    <button
                      type="button"
                      disabled={actingId === r.id}
                      onClick={() => handleToggle(r.id)}
                      className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[10px] font-bold cursor-pointer transition-colors ${
                        r.enabled
                          ? 'bg-emerald-50 text-emerald-700 border border-emerald-200 hover:bg-emerald-100'
                          : 'bg-slate-100 text-slate-500 border border-slate-200 hover:bg-slate-200'
                      }`}
                    >
                      {r.enabled ? <CheckCircle2 className="w-3 h-3 text-emerald-600" /> : <XCircle className="w-3 h-3" />}
                      {r.enabled ? 'ACTIVE' : 'PAUSED'}
                    </button>
                  </td>
                  <td className="py-3.5 px-4 text-right">
                    <button
                      type="button"
                      onClick={() => onDelete(r.id)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 transition-colors"
                      title="Delete Rule"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
