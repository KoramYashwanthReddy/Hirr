import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { EmergencyControlsPanel } from '../../../system-admin/components/automations/emergency/EmergencyControlsPanel';
import { useAutomationEmergency } from '../../../system-admin/hooks/useSystemAdminAutomationsSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminAutomationEmergencyPageProps {
  activeRole?: string;
}

export const SystemAdminAutomationEmergencyPage: React.FC<SystemAdminAutomationEmergencyPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { status, loading, updating, refresh, updateControl } = useAutomationEmergency();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Emergency Controls">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Automation Emergency Controls &amp; Kill Switches
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Multi-tier kill switches, global circuit breakers, and targeted action-type safety overrides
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

        <EmergencyControlsPanel
          status={status}
          loading={loading}
          updating={updating}
          onUpdateControl={updateControl}
          onRefresh={refresh}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAutomationEmergencyPage = SystemAdminAutomationEmergencyPage;
