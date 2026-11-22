import React from 'react';
import { useSystemAdminDiagnostics } from '../../hooks/useSystemAdminDiagnostics';
import { DiagnosticsOverviewSection } from '../../components/infrastructure/DiagnosticsOverviewSection';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../sections';

export const SystemAdminDiagnosticsPage: React.FC = () => {
  const { report, loading, error, refresh } = useSystemAdminDiagnostics();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="System Diagnostics">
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
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
