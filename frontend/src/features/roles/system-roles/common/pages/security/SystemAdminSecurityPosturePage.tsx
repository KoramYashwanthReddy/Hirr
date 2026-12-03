import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { SecurityPostureKpiCards, SecurityFindingsTable } from '../../../system-admin/components/security';
import { useSecurityPosture } from '../../../system-admin/hooks/useSystemAdminSecuritySuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminSecurityPosturePageProps {
  activeRole?: string;
}

export const SystemAdminSecurityPosturePage: React.FC<SystemAdminSecurityPosturePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    posture, findings, loading, severityFilter, setSeverityFilter,
    statusFilter, setStatusFilter, refresh, verifyFinding,
  } = useSecurityPosture();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Security Posture">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Security Posture &amp; Threat Hardening
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Real-time platform defense telemetry, OWASP &amp; CIS compliance findings, and zero-trust verification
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

        <SecurityPostureKpiCards posture={posture} loading={loading} />

        <SecurityFindingsTable
          findings={findings}
          loading={loading}
          severityFilter={severityFilter}
          onSeverityChange={setSeverityFilter}
          statusFilter={statusFilter}
          onStatusChange={setStatusFilter}
          onVerify={verifyFinding}
          onRefresh={refresh}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemSecurityPosturePage = SystemAdminSecurityPosturePage;
