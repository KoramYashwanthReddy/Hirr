import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { SecuritySupplyChainPanel } from '../../../system-admin/components/security';
import { useSecuritySupplyChain } from '../../../system-admin/hooks/useSystemAdminSecuritySuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminSecuritySupplyChainPageProps {
  activeRole?: string;
}

export const SystemAdminSecuritySupplyChainPage: React.FC<SystemAdminSecuritySupplyChainPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { summary, vulnerabilities, loading, refresh, triageVulnerability, runScan } = useSecuritySupplyChain();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Supply Chain">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Supply Chain Security &amp; Vulnerabilities
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Software Bill of Materials (SBOM), CVE tracking, dependency license compliance, and package scans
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

        <SecuritySupplyChainPanel
          summary={summary}
          vulnerabilities={vulnerabilities}
          loading={loading}
          onTriage={triageVulnerability}
          onRunScan={runScan}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemSecuritySupplyChainPage = SystemAdminSecuritySupplyChainPage;
