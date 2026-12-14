import React, { useCallback, useEffect, useState } from 'react';
import { AdminConsoleLayout } from '../../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../../system-admin/sections';
import { BackgroundJobItem, BillingOperationsOverview, systemAdminBillingOpsApi } from '../../../../system-admin/api/system-admin-billing-ops.api';
import { BillingOperationsPanel } from '../../../../system-admin/components/billing/BillingOperationsPanel';
import { ServerCog } from 'lucide-react';

export interface SystemAdminBillingOperationsPageProps {
  activeRole?: string;
}

export const SystemAdminBillingOperationsPage: React.FC<SystemAdminBillingOperationsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const [data, setData] = useState<{ overview: BillingOperationsOverview; jobs: BackgroundJobItem[] } | null>(null);
  const [loading, setLoading] = useState(true);
  const [feedback, setFeedback] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setData(await systemAdminBillingOpsApi.fetchOperations());
    setLoading(false);
  }, []);

  useEffect(() => { load(); }, [load]);

  const handleAction = async (action: string) => {
    const res = await systemAdminBillingOpsApi.runAction(action);
    setFeedback(res.message);
    if (res.success) await load();
  };

  const handleFlush = async () => {
    const res = await systemAdminBillingOpsApi.flushBillingCache();
    setFeedback(res.message);
  };

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Billing Operations & Jobs">
      <main className={systemAdminStyles.main}>
        <div className="flex items-center gap-2.5">
          <ServerCog className="w-5 h-5 text-blue-600" />
          <div>
            <h1 className="text-xl font-bold text-slate-900 tracking-tight">Billing Operations, Sweeps &amp; Cache Control</h1>
            <p className="text-xs text-slate-500 mt-0.5">Live operational telemetry, scheduled renewal/dunning jobs, and billing cache controls.</p>
          </div>
        </div>
        {feedback && <div className="p-3 rounded-xl bg-blue-50 border border-blue-200 text-blue-900 text-xs">{feedback}</div>}
        {loading || !data ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200 text-xs">Loading billing operations…</div>
        ) : (
          <BillingOperationsPanel overview={data.overview} jobs={data.jobs} onRunAction={handleAction} onFlushCache={handleFlush} />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
