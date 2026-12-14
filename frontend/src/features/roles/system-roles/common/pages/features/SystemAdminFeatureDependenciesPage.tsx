import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { FeatureDependenciesTable } from '../../../system-admin/components/features/dependencies/FeatureDependenciesTable';
import { useFeatureDependencies } from '../../../system-admin/hooks/useSystemAdminFeaturesSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminFeatureDependenciesPageProps {
  activeRole?: string;
}

export const SystemAdminFeatureDependenciesPage: React.FC<SystemAdminFeatureDependenciesPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    dependencies, stats, loading, error, search, setSearch, status, setStatus,
    refresh, create, deactivate, remove,
  } = useFeatureDependencies();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Feature Dependencies">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Feature Flag Dependency Graph
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Hierarchical prerequisites, blocking dependencies, and cross-flag activation rules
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
          <FeatureDependenciesTable
            dependencies={dependencies} stats={stats} loading={loading}
            search={search} onSearchChange={setSearch}
            status={status} onStatusChange={setStatus}
            onCreate={create} onDeactivate={deactivate} onDelete={remove}
          />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemFeatureDependenciesPage = SystemAdminFeatureDependenciesPage;
