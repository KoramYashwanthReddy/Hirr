import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { FeatureAuditTable } from '../../../system-admin/components/features/audit/FeatureAuditTable';
import { useFeatureAudit } from '../../../system-admin/hooks/useSystemAdminFeaturesSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminFeatureAuditPageProps {
  activeRole?: string;
}

export const SystemAdminFeatureAuditPage: React.FC<SystemAdminFeatureAuditPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    auditLogs, stats, loading, error, search, setSearch, category, setCategory,
    outcome, setOutcome, resourceType, setResourceType, securityOnly, setSecurityOnly,
    page, setPage, total, refresh,
  } = useFeatureAudit();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Feature Audit Trail">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Feature Flag Governance &amp; Audit Trail
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Immutable security event logs for flag creations, updates, toggles, overrides, and rollouts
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
          <FeatureAuditTable
            auditLogs={auditLogs} stats={stats} loading={loading}
            search={search} onSearchChange={setSearch}
            category={category} onCategoryChange={setCategory}
            outcome={outcome} onOutcomeChange={setOutcome}
            resourceType={resourceType} onResourceTypeChange={setResourceType}
            securityOnly={securityOnly} onSecurityOnlyChange={setSecurityOnly}
            page={page} total={total} onPageChange={setPage}
          />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemFeatureAuditPage = SystemAdminFeatureAuditPage;
