import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { SecurityTenantIsolationTable } from '../../../system-admin/components/security';
import { useSecurityTenant } from '../../../system-admin/hooks/useSystemAdminSecuritySuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminSecurityTenantPageProps {
  activeRole?: string;
}

export const SystemAdminSecurityTenantPage: React.FC<SystemAdminSecurityTenantPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { summary, policies, grants, loading, refresh, grantAccess, revokeAccess } = useSecurityTenant();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Tenant Isolation">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Enterprise Tenant Isolation &amp; Boundaries
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Fail-closed multi-tenant boundaries, row-level fences, and dual-control cross-company authorization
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

        <SecurityTenantIsolationTable
          summary={summary}
          policies={policies}
          grants={grants}
          loading={loading}
          onGrantAccess={grantAccess}
          onRevokeAccess={revokeAccess}
        />

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemSecurityTenantPage = SystemAdminSecurityTenantPage;
