import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { AutomationKpiCards } from '../../../system-admin/components/automations/registry/AutomationKpiCards';
import { AutomationRulesTable } from '../../../system-admin/components/automations/registry/AutomationRulesTable';
import { useAutomationRules } from '../../../system-admin/hooks/useSystemAdminAutomationsSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';
import { useNavigate } from 'react-router-dom';

export interface SystemAdminAutomationsDirectoryPageProps {
  activeRole?: string;
}

export const SystemAdminAutomationsDirectoryPage: React.FC<SystemAdminAutomationsDirectoryPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    rules, stats, emergencyStatus, loading, search, setSearch,
    status, setStatus, refresh, toggle, remove,
  } = useAutomationRules();
  const navigate = useNavigate();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Automations Engine">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Automation Rules &amp; Workflow Engine
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Event-driven automation rules, background execution workers, and emergency governance controls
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

        <AutomationKpiCards stats={stats} emergencyStatus={emergencyStatus} loading={loading} />

        <AutomationRulesTable
          rules={rules}
          loading={loading}
          search={search}
          onSearchChange={setSearch}
          status={status}
          onStatusChange={setStatus}
          onToggle={toggle}
          onDelete={remove}
          onOpenCreate={() => navigate('/system-admin/automations/builder')}
          onRefresh={refresh}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemAutomationsDirectoryPage = SystemAdminAutomationsDirectoryPage;
