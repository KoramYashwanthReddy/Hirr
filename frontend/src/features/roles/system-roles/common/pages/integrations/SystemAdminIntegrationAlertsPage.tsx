import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { IntegrationAlertIncidentsTable } from '../../../system-admin/components/integrations/IntegrationAlertIncidentsTable';
import { useSystemAdminIntegrationOps } from '../../../system-admin/hooks/useSystemAdminIntegrationOps';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminIntegrationAlertsPageProps {
  activeRole?: string;
}

export const SystemAdminIntegrationAlertsPage: React.FC<SystemAdminIntegrationAlertsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    alertMetrics,
    incidents,
    rules,
    loading,
    error,
    refresh,
    acknowledgeAlert,
    resolveAlert,
    toggleRule,
  } = useSystemAdminIntegrationOps();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Alerts & Anomaly Incidents">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Alerts &amp; Incident Queue
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Real-time anomaly detection, incident response, and triage management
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

        {error && <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-800">{error}</div>}
        <IntegrationAlertIncidentsTable
          metrics={alertMetrics}
          incidents={incidents}
          rules={rules}
          onAcknowledge={acknowledgeAlert}
          onResolve={resolveAlert}
          onToggleRule={toggleRule}
          loading={loading}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemIntegrationAlertsPage = SystemAdminIntegrationAlertsPage;
