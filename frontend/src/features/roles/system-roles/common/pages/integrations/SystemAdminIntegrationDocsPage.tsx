import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationDeveloperDocsViewer } from '../../../system-admin/components/integrations/IntegrationDeveloperDocsViewer';
import { useSystemAdminIntegrationInsights } from '../../../system-admin/hooks/useSystemAdminIntegrationInsights';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminIntegrationDocsPageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationDocsPage: React.FC<SystemAdminIntegrationDocsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { apiDoc, activeTopic, setActiveTopic, loading, refresh } =
    useSystemAdminIntegrationInsights();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Developer Portal & API Docs">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Developer Portal &amp; API Specifications
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Interactive endpoints schema, curl examples, authentication protocols, and payload guides
            </p>
          </div>
          <button
            type="button"
            onClick={refresh}
            className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>

        <IntegrationDeveloperDocsViewer
          apiDoc={apiDoc}
          activeTopic={activeTopic}
          onSelectTopic={setActiveTopic}
          loading={loading}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemIntegrationDocsPage = SystemAdminIntegrationDocsPage;
