import React from 'react';
import { FileSignature, Plus, Check, Pause, Play, Send, XCircle } from 'lucide-react';
import { EnterpriseContractItem } from '../../types/system-admin-enterprise.types';

export interface EnterpriseContractsPanelProps {
  contracts: EnterpriseContractItem[];
  statusFilter: string;
  onFilterChange: (status: string) => void;
  onOpenCreate: () => void;
  onLifecycleAction: (id: number | string, action: 'submit' | 'approve' | 'publish' | 'suspend' | 'resume' | 'terminate') => void;
}

const STATUS_BADGE: Record<string, string> = {
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  PUBLISHED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  PENDING_APPROVAL: 'bg-amber-50 text-amber-700 border-amber-200',
  SUBMITTED: 'bg-amber-50 text-amber-700 border-amber-200',
  SUSPENDED: 'bg-rose-50 text-rose-700 border-rose-200',
  TERMINATED: 'bg-slate-100 text-slate-600 border-slate-200',
  DRAFT: 'bg-blue-50 text-blue-700 border-blue-200',
};

export const EnterpriseContractsPanel: React.FC<EnterpriseContractsPanelProps> = ({
  contracts,
  statusFilter,
  onFilterChange,
  onOpenCreate,
  onLifecycleAction,
}) => {
  const activeCount = contracts.filter((c) => c.status === 'ACTIVE' || c.status === 'PUBLISHED').length;
  const pendingCount = contracts.filter((c) => c.status === 'PENDING_APPROVAL' || c.status === 'SUBMITTED').length;
  const draftCount = contracts.filter((c) => c.status === 'DRAFT').length;

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
        {[
          { label: 'Total Contracts', value: contracts.length },
          { label: 'Active / Published', value: activeCount },
          { label: 'Pending Approval', value: pendingCount },
          { label: 'Drafts', value: draftCount },
        ].map((kpi) => (
          <div key={kpi.label} className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
            <p className="text-[11px] font-semibold text-slate-500 uppercase tracking-wide">{kpi.label}</p>
            <p className="text-2xl font-bold text-slate-900 mt-1 font-mono">{kpi.value}</p>
          </div>
        ))}
      </div>

      <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex flex-wrap gap-1.5">
            {['ALL', 'DRAFT', 'PENDING_APPROVAL', 'ACTIVE', 'SUSPENDED'].map((st) => (
              <button
                key={st}
                type="button"
                onClick={() => onFilterChange(st)}
                className={`px-3 py-1.5 rounded-lg text-xs font-bold cursor-pointer ${statusFilter === st ? 'bg-blue-600 text-white' : 'bg-slate-100 text-slate-600 hover:bg-slate-200'}`}
              >
                {st.replace('_', ' ')}
              </button>
            ))}
          </div>
          <button type="button" onClick={onOpenCreate} className="px-3.5 py-2 rounded-xl bg-blue-600 text-white text-xs font-bold hover:bg-blue-700 cursor-pointer flex items-center gap-1.5 self-start sm:self-auto">
            <Plus className="w-3.5 h-3.5" /> New Enterprise Contract
          </button>
        </div>

        {contracts.length === 0 ? (
          <div className="py-12 text-center text-xs text-slate-500">
            <FileSignature className="w-8 h-8 text-slate-300 mx-auto mb-2" />
            No enterprise contracts found for this filter.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                  <th className="py-2.5 pr-4">Contract</th>
                  <th className="py-2.5 pr-4">Organization</th>
                  <th className="py-2.5 pr-4">ACV</th>
                  <th className="py-2.5 pr-4">Term</th>
                  <th className="py-2.5 pr-4">Status</th>
                  <th className="py-2.5 text-right">Lifecycle Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {contracts.map((c) => (
                  <tr key={c.id} className="hover:bg-slate-50/70">
                    <td className="py-3 pr-4 font-mono font-bold text-slate-900">{c.contractNumber}</td>
                    <td className="py-3 pr-4 text-slate-700 font-medium">{c.organizationName}</td>
                    <td className="py-3 pr-4 font-mono font-semibold text-slate-900">{c.currency} {c.annualContractValue.toLocaleString('en-IN')}</td>
                    <td className="py-3 pr-4 text-slate-500 font-mono">{c.effectiveFrom} → {c.effectiveTo}</td>
                    <td className="py-3 pr-4">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${STATUS_BADGE[c.status] || 'bg-slate-100 text-slate-700 border-slate-200'}`}>
                        {c.status}
                      </span>
                    </td>
                    <td className="py-3 text-right">
                      <div className="inline-flex items-center gap-1">
                        {c.status === 'DRAFT' && (
                          <button type="button" onClick={() => onLifecycleAction(c.id, 'submit')} title="Submit for Approval" className="p-1.5 rounded-lg bg-blue-50 text-blue-700 hover:bg-blue-100 cursor-pointer"><Send className="w-3.5 h-3.5" /></button>
                        )}
                        {(c.status === 'SUBMITTED' || c.status === 'PENDING_APPROVAL') && (
                          <button type="button" onClick={() => onLifecycleAction(c.id, 'approve')} title="Approve Contract" className="p-1.5 rounded-lg bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer"><Check className="w-3.5 h-3.5" /></button>
                        )}
                        {c.status === 'APPROVED' && (
                          <button type="button" onClick={() => onLifecycleAction(c.id, 'publish')} title="Publish Contract" className="p-1.5 rounded-lg bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer"><Play className="w-3.5 h-3.5" /></button>
                        )}
                        {(c.status === 'ACTIVE' || c.status === 'PUBLISHED') && (
                          <button type="button" onClick={() => onLifecycleAction(c.id, 'suspend')} title="Suspend" className="p-1.5 rounded-lg bg-amber-50 text-amber-700 hover:bg-amber-100 cursor-pointer"><Pause className="w-3.5 h-3.5" /></button>
                        )}
                        {c.status === 'SUSPENDED' && (
                          <button type="button" onClick={() => onLifecycleAction(c.id, 'resume')} title="Resume" className="p-1.5 rounded-lg bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer"><Play className="w-3.5 h-3.5" /></button>
                        )}
                        {c.status !== 'TERMINATED' && (
                          <button type="button" onClick={() => onLifecycleAction(c.id, 'terminate')} title="Terminate" className="p-1.5 rounded-lg bg-rose-50 text-rose-700 hover:bg-rose-100 cursor-pointer"><XCircle className="w-3.5 h-3.5" /></button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};
