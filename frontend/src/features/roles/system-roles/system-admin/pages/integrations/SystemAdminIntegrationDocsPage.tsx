import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationDeveloperDocsViewer } from '../../components/integrations/IntegrationDeveloperDocsViewer';
import { useSystemAdminIntegrationInsights } from '../../hooks/useSystemAdminIntegrationInsights';
import { RefreshCw } from 'lucide-react';

export const SystemAdminIntegrationDocsPage: React.FC = () => {
  const { apiDoc, activeTopic, setActiveTopic, loading, refresh } =
    useSystemAdminIntegrationInsights();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Developer Portal & API Docs">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Developer Portal &amp; API Specifications
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              Interactive endpoints schema, curl examples, authentication protocols, and payload guides
            </p>
          </div>
          <button
            onClick={refresh}
            className="px-3 py-1.5 text-xs font-medium rounded-lg border border-border/40 bg-card hover:bg-muted text-foreground transition inline-flex items-center gap-1.5"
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
      </div>
    </AdminConsoleLayout>
  );
};
