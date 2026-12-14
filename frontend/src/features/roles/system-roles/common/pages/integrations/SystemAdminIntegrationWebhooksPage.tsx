import React, { useState } from 'react';
import { Plus, RefreshCw } from 'lucide-react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationInboundWebhooksTable } from '../../../system-admin/components/integrations/IntegrationInboundWebhooksTable';
import { CreateOutboundWebhookModal } from '../../../system-admin/components/integrations/CreateOutboundWebhookModal';
import { useSystemAdminIntegrationWebhooks } from '../../../system-admin/hooks/useSystemAdminIntegrationWebhooks';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';

export interface SystemAdminIntegrationWebhooksPageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationWebhooksPage: React.FC<SystemAdminIntegrationWebhooksPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    stats, events, outboundWebhooks, loading, error, replayingId, refresh, replayEvent, createWebhook, deleteWebhook,
  } = useSystemAdminIntegrationWebhooks();
  const [modalOpen, setModalOpen] = useState(false);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Webhooks & Event Stream">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">Webhooks &amp; Inbound Ingest</h1>
            <p className="text-xs text-slate-500 mt-1">Inbound webhook verification streams, dead-letter recovery, and outbound dispatcher endpoints</p>
          </div>
          <div className="flex items-center gap-2">
            <button type="button" onClick={() => setModalOpen(true)} className="px-3.5 py-2 text-xs font-semibold rounded-xl bg-blue-600 hover:bg-blue-700 text-white inline-flex items-center gap-1.5 shadow-xs cursor-pointer">
              <Plus className="w-3.5 h-3.5" /> Register Webhook
            </button>
            <button type="button" onClick={refresh} className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 shadow-xs cursor-pointer">
              <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} /> Sync
            </button>
          </div>
        </div>
        {error && <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-800">{error}</div>}
        <IntegrationInboundWebhooksTable stats={stats} events={events} outboundWebhooks={outboundWebhooks} onReplay={replayEvent} onDeleteOutbound={deleteWebhook} replayingId={replayingId} loading={loading} />
        <CreateOutboundWebhookModal isOpen={modalOpen} onClose={() => setModalOpen(false)} onSubmit={createWebhook} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemIntegrationWebhooksPage = SystemAdminIntegrationWebhooksPage;
