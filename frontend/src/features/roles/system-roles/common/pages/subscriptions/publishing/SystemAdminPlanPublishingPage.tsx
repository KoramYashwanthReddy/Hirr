import React, { useCallback, useEffect, useState } from 'react';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { PlanReleaseItem, systemAdminPublishingApi } from '../../../../system-admin/api/system-admin-publishing.api';
import { PlanPublishingPanel } from '../../../../system-admin/components/subscriptions/PlanPublishingPanel';
import { GitBranch } from 'lucide-react';

export interface SystemAdminPlanPublishingPageProps {
  activeRole?: string;
}

export const SystemAdminPlanPublishingPage: React.FC<SystemAdminPlanPublishingPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const [releases, setReleases] = useState<PlanReleaseItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [feedback, setFeedback] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setReleases(await systemAdminPublishingApi.listReleases());
    setLoading(false);
  }, []);

  useEffect(() => { load(); }, [load]);

  const handleAction = async (planId: number | string, versionId: number | string, action: 'validate' | 'publish' | 'deprecate') => {
    const res = await systemAdminPublishingApi.runVersionAction(planId, versionId, action);
    setFeedback(res.message);
    if (res.success) await load();
  };

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Controlled Plan Publishing">
      <main className={systemAdminStyles.main}>
        <div className="flex items-center gap-2.5">
          <GitBranch className="w-5 h-5 text-blue-600" />
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Controlled Plan Publishing &amp; Versioning</h1>
            <p className="text-xs text-slate-500 mt-0.5">Validate draft plan versions, inspect release readiness, and publish or deprecate tiers safely.</p>
          </div>
        </div>
        {feedback && <div className="p-3 rounded-xl bg-blue-50 border border-blue-200 text-blue-900 text-xs">{feedback}</div>}
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200 text-xs">Loading plan releases…</div>
        ) : (
          <PlanPublishingPanel releases={releases} onAction={handleAction} />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
