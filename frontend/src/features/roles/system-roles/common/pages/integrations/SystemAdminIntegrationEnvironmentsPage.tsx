import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationEnvironmentsPanel } from '../../../system-admin/components/integrations/IntegrationEnvironmentsPanel';
import { useSystemAdminIntegrationOps } from '../../../system-admin/hooks/useSystemAdminIntegrationOps';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminIntegrationEnvironmentsPageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationEnvironmentsPage: React.FC<SystemAdminIntegrationEnvironmentsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { environments, loading, refresh } = useSystemAdminIntegrationOps();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Environments & Configuration Topology">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Environments &amp; Configuration
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Multi-environment progression, staging drift control, and configuration promotion
            </p>
          </div>
          <button
            type="button"
            onClick={refresh}
            className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Sync
          </button>
        </div>

        <IntegrationEnvironmentsPanel environments={environments} loading={loading} />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemIntegrationEnvironmentsPage = SystemAdminIntegrationEnvironmentsPage;
