import React from 'react';
import { useSystemAdminDiagnostics } from '../../../system-admin/hooks/useSystemAdminDiagnostics';
import { DiagnosticsOverviewSection } from '../../../system-admin/components/infrastructure/DiagnosticsOverviewSection';
import { AuthorizationPerformanceSection } from '../../../system-admin/components/infrastructure/AuthorizationPerformanceSection';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';

export interface SystemAdminDiagnosticsPageProps {
  activeRole?: string;
}

export const SystemAdminDiagnosticsPage: React.FC<SystemAdminDiagnosticsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { report, loading, error, refresh } = useSystemAdminDiagnostics();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="System Diagnostics">
      <main className={systemAdminStyles.main}>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Executing runtime diagnostics...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <DiagnosticsOverviewSection report={report} onRefresh={refresh} />
        )}
        <AuthorizationPerformanceSection />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemDiagnosticsPage = SystemAdminDiagnosticsPage;
