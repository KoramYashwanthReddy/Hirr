import React, { useState } from 'react';
import { useSystemAdminPlans } from '../../../../system-admin/hooks/useSystemAdminPlans';
import { PlansHeaderSection } from '../../../../system-admin/components/plans/PlansHeaderSection';
import { PlanCard } from '../../../../system-admin/components/plans/PlanCard';
import { PlanDetailsModal } from '../../../../system-admin/components/plans/PlanDetailsModal';
import { CreatePlanModal } from '../../../../system-admin/components/plans/CreatePlanModal';
import { PlanDefinition } from '../../../../system-admin/types/system-admin-billing.types';
import { AdminConsoleLayout } from '../../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { Tag, CheckCircle2 } from 'lucide-react';

export interface SystemAdminPlansPageProps {
  activeRole?: string;
}

export const SystemAdminPlansPage: React.FC<SystemAdminPlansPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    plans, allPlans, loading, error, actionSuccess, clearActionSuccess,
    audienceFilter, setAudienceFilter, updatePlanStatus, createPlan,
  } = useSystemAdminPlans();
  const [selectedPlan, setSelectedPlan] = useState<PlanDefinition | null>(null);
  const [createModalOpen, setCreateModalOpen] = useState(false);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Plan Catalog">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
              <span>{actionSuccess}</span>
            </div>
            <button type="button" onClick={clearActionSuccess} className="text-[11px] font-bold text-emerald-700 hover:underline">
              Dismiss
            </button>
          </div>
        )}
        <PlansHeaderSection plans={allPlans} audienceFilter={audienceFilter} onAudienceChange={setAudienceFilter} onCreateNewPlan={() => setCreateModalOpen(true)} />
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading plan catalog...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : plans.length === 0 ? (
          <div className="p-12 text-center bg-white rounded-2xl border border-slate-200">
            <Tag className="w-10 h-10 text-slate-300 mx-auto mb-2" />
            <h3 className="text-sm font-bold text-slate-800">No Plans Configured</h3>
            <p className="text-xs text-slate-500 mt-1">There are no subscription plans matching this audience filter.</p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {plans.map((p: PlanDefinition) => (
              <PlanCard key={p.id} plan={p} onSelect={setSelectedPlan} onStatusChange={updatePlanStatus} />
            ))}
          </div>
        )}
        <SystemAdminFooterSection />
      </main>
      <PlanDetailsModal plan={selectedPlan} onClose={() => setSelectedPlan(null)} />
      <CreatePlanModal isOpen={createModalOpen} onClose={() => setCreateModalOpen(false)} onSubmit={createPlan} />
    </AdminConsoleLayout>
  );
};

export const SystemPlansPage = SystemAdminPlansPage;
