import React, { useState } from 'react';
import { useSystemAdminPlanBuilder } from '../../../hooks/useSystemAdminPlanBuilder';
import { PlanCreateFormSection } from '../../../components/plans/PlanCreateFormSection';
import { PlanCompareModal } from '../../../components/plans/PlanCompareModal';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../sections';
import { CheckCircle2, Scale } from 'lucide-react';

export const SystemAdminPlanBuilderPage: React.FC = () => {
  const { plans, loading, error, actionSuccess, clearSuccess, comparison, comparePlans, clearComparison, createPlan } = useSystemAdminPlanBuilder();
  const [compareA, setCompareA] = useState<number | ''>('');
  const [compareB, setCompareB] = useState<number | ''>('');

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Plan Builder &amp; Entitlement Studio">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2"><CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" /><span>{actionSuccess}</span></div>
            <button type="button" onClick={clearSuccess} className="text-[11px] font-bold text-emerald-700 hover:underline">Dismiss</button>
          </div>
        )}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Dynamic Subscription Plan Builder</h1>
            <p className="text-xs text-slate-500 mt-0.5">Author plans, configure quota limits, and publish pricing tiers to the live catalog.</p>
          </div>
          {(plans?.length || 0) >= 2 && (
            <div className="flex items-center gap-2 bg-white p-1.5 rounded-xl border border-slate-200 shadow-2xs">
              <select value={compareA} onChange={(e) => setCompareA(Number(e.target.value))} className="px-2 py-1 text-xs border rounded-lg">
                <option value="">Plan A</option>
                {(plans || []).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
              </select>
              <select value={compareB} onChange={(e) => setCompareB(Number(e.target.value))} className="px-2 py-1 text-xs border rounded-lg">
                <option value="">Plan B</option>
                {(plans || []).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
              </select>
              <button
                type="button"
                disabled={!compareA || !compareB}
                onClick={() => compareA && compareB && comparePlans(Number(compareA), Number(compareB))}
                className="px-3 py-1 bg-slate-800 text-white rounded-lg text-xs font-bold hover:bg-slate-900 flex items-center gap-1 disabled:opacity-40 cursor-pointer"
              >
                <Scale className="w-3.5 h-3.5" /> Compare
              </button>
            </div>
          )}
        </div>
        {error && <div className="p-4 bg-rose-50 text-rose-700 rounded-xl text-xs border border-rose-200">{error}</div>}
        <PlanCreateFormSection onCreate={createPlan} />
        <SystemAdminFooterSection />
      </main>
      <PlanCompareModal comparison={comparison} onClose={clearComparison} />
    </AdminConsoleLayout>
  );
};
