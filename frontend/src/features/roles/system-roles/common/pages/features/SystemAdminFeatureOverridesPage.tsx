import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { CompanyOverridesTable } from '../../../system-admin/components/features/overrides/CompanyOverridesTable';
import { useCompanyOverrides } from '../../../system-admin/hooks/useSystemAdminFeaturesSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminFeatureOverridesPageProps {
  activeRole?: string;
}

export const SystemAdminFeatureOverridesPage: React.FC<SystemAdminFeatureOverridesPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    overrides, stats, loading, error, search, setSearch, status, setStatus,
    overrideType, setOverrideType, page, setPage, total,
    refresh, create, update, revoke,
  } = useCompanyOverrides();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Tenant Overrides">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Tenant &amp; Company Overrides
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Company scoped feature availability overrides. Authorization remains enforced by backend policies.
            </p>
          </div>
          <button
            type="button" onClick={refresh}
            className="px-3.5 py-2 text-xs font-semibold rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 inline-flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>

        {error && <p role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}

        {!error && (
          <CompanyOverridesTable
            overrides={overrides} stats={stats} loading={loading}
            search={search} onSearchChange={setSearch}
            status={status} onStatusChange={setStatus}
            overrideType={overrideType} onOverrideTypeChange={setOverrideType}
            page={page} total={total} onPageChange={setPage}
            onCreate={create} onUpdate={update} onRevoke={revoke}
          />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemFeatureOverridesPage = SystemAdminFeatureOverridesPage;
