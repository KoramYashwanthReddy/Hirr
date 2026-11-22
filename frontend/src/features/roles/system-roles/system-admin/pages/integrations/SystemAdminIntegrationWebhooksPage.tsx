import React from 'react';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { IntegrationInboundWebhooksTable } from '../../components/integrations/IntegrationInboundWebhooksTable';
import { useSystemAdminIntegrationWebhooks } from '../../hooks/useSystemAdminIntegrationWebhooks';
import { RefreshCw } from 'lucide-react';

export const SystemAdminIntegrationWebhooksPage: React.FC = () => {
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
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Webhooks & Event Stream">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h2 className="text-xl font-bold font-space-grotesk tracking-tight text-foreground">
              Webhooks &amp; Inbound Ingest
            </h2>
            <p className="text-xs text-muted-foreground mt-0.5">
              Inbound webhook verification streams, dead-letter recovery, and outbound dispatcher endpoints
            </p>
          </div>
          <button
            onClick={refresh}
            className="px-3 py-1.5 text-xs font-medium rounded-lg border border-border/40 bg-card hover:bg-muted text-foreground transition inline-flex items-center gap-1.5"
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
      </div>
    </AdminConsoleLayout>
  );
};
