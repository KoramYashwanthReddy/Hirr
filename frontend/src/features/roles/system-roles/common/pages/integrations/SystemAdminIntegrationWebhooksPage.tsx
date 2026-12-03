import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationInboundWebhooksTable } from '../../../system-admin/components/integrations/IntegrationInboundWebhooksTable';
import { useSystemAdminIntegrationWebhooks } from '../../../system-admin/hooks/useSystemAdminIntegrationWebhooks';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminIntegrationWebhooksPageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationWebhooksPage: React.FC<SystemAdminIntegrationWebhooksPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    stats,
    events,
    outboundWebhooks,
    loading,
    replayingId,
    refresh,
    replayEvent,
    deleteWebhook,
  } = useSystemAdminIntegrationWebhooks();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Webhooks & Event Stream">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Webhooks &amp; Inbound Ingest
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Inbound webhook verification streams, dead-letter recovery, and outbound dispatcher endpoints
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

        <IntegrationInboundWebhooksTable
          stats={stats}
          events={events}
          outboundWebhooks={outboundWebhooks}
          onReplay={replayEvent}
          onDeleteOutbound={deleteWebhook}
          replayingId={replayingId}
          loading={loading}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemIntegrationWebhooksPage = SystemAdminIntegrationWebhooksPage;
