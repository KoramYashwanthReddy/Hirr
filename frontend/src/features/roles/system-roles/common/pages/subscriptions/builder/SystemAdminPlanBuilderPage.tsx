import React, { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CheckCircle2 } from 'lucide-react';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { useSystemAdminPlanBuilder } from '../../../../system-admin/hooks/useSystemAdminPlanBuilder';
import { PlanBuilderHeaderBar } from '../../../../system-admin/components/plan-builder/PlanBuilderHeaderBar';
import { PlanSelectorGrid } from '../../../../system-admin/components/plan-builder/PlanSelectorGrid';
import { PlanFeatureWorkspace } from '../../../../system-admin/components/plan-builder/PlanFeatureWorkspace';
import { ReviewConfigurationModal } from '../../../../system-admin/components/plan-builder/ReviewConfigurationModal';
import { PlanCompareModal } from '../../../../system-admin/components/plan-builder/PlanCompareModal';
import { PlanCreateModal } from '../../../../system-admin/components/plan-builder/PlanCreateModal';
import { PlanVersionGovernanceModal } from '../../../../system-admin/components/plan-builder/PlanVersionGovernanceModal';

export interface SystemAdminPlanBuilderPageProps {
  activeRole?: string;
}

export const SystemAdminPlanBuilderPage: React.FC<SystemAdminPlanBuilderPageProps> = ({ activeRole = 'SYSTEM_ADMIN' }) => {
  const [searchParams] = useSearchParams();
  const initialPlanId = searchParams.get('planId') ? Number(searchParams.get('planId')) : null;
  const pb = useSystemAdminPlanBuilder(initialPlanId);
  const [compareOpen, setCompareOpen] = useState(false);
  const [createOpen, setCreateOpen] = useState(() => searchParams.get('create') === '1');
  const [governanceOpen, setGovernanceOpen] = useState(false);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Dynamic Subscription Plan Builder">
      <main className={systemAdminStyles.main}>
        <PlanBuilderHeaderBar audienceFilter={pb.audienceFilter} onAudienceChange={pb.setAudienceFilter} onOpenCompare={() => setCompareOpen(true)} onOpenCreate={() => setCreateOpen(true)} />
        {pb.success && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <span className="flex items-center gap-2"><CheckCircle2 className="w-4 h-4 text-emerald-600" />{pb.success}</span>
            <button type="button" onClick={pb.clearMessages} className="font-bold hover:underline cursor-pointer">Dismiss</button>
          </div>
        )}
        {pb.error && <div className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs">{pb.error}</div>}
        {pb.loadingPlans ? (
          <div className="p-10 rounded-2xl bg-white border border-slate-200 text-center text-xs text-slate-400">Loading subscription plans…</div>
        ) : (
          <PlanSelectorGrid plans={pb.plans} selectedPlanId={pb.selectedConfig?.planId} onSelect={pb.selectPlan} onStatusChange={pb.updateStatus} onDelete={pb.deletePlan} />
        )}
        {pb.loadingConfig ? (
          <div className="p-10 rounded-2xl bg-white border border-slate-200 text-center text-xs text-slate-400">Loading plan feature matrix…</div>
        ) : pb.selectedConfig && (
          <PlanFeatureWorkspace config={pb.selectedConfig} features={pb.draftFeatures} dirtyCount={pb.dirtyCount} saving={pb.saving} onUpdateFeature={pb.updateFeature} onBatchToggle={pb.batchToggleEligible} onReset={pb.resetChanges} onReview={pb.openReview} onSaveDraft={pb.saveDraftVersion} onOpenGovernance={() => setGovernanceOpen(true)} />
        )}
        <SystemAdminFooterSection />
      </main>
      <ReviewConfigurationModal review={pb.reviewData} saving={pb.saving} onClose={pb.closeReview} onConfirm={pb.commitSave} />
      <PlanCompareModal isOpen={compareOpen} plans={pb.plans} onClose={() => setCompareOpen(false)} />
      <PlanCreateModal isOpen={createOpen} saving={pb.saving} onClose={() => setCreateOpen(false)} onSubmit={pb.createPlan} />
      <PlanVersionGovernanceModal isOpen={governanceOpen} planId={pb.selectedConfig?.planId ?? null} planName={pb.selectedConfig?.planName ?? ''} onClose={() => setGovernanceOpen(false)} onChanged={() => pb.selectedConfig && void pb.selectPlan(pb.selectedConfig.planId)} />
    </AdminConsoleLayout>
  );
};

export const SystemPlanBuilderPage = SystemAdminPlanBuilderPage;
