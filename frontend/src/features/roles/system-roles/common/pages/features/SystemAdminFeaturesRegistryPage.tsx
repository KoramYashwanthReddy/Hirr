import React, { useState } from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { FeatureFlagsKpis } from '../../../system-admin/components/features/registry/FeatureFlagsKpis';
import { FeatureFlagsTable } from '../../../system-admin/components/features/registry/FeatureFlagsTable';
import { CreateFeatureFlagDrawer } from '../../../system-admin/components/features/registry/CreateFeatureFlagDrawer';
import { useFeatureFlagRegistry } from '../../../system-admin/hooks/useSystemAdminFeaturesSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminFeaturesRegistryPageProps {
  activeRole?: string;
}

export const SystemAdminFeaturesRegistryPage: React.FC<SystemAdminFeaturesRegistryPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    features, environments, stats, loading, error, search, setSearch,
    category, setCategory, status, setStatus, page, setPage, size, setSize,
    total, refresh, toggle, create, update, archive, resetFilters,
  } = useFeatureFlagRegistry();
  const [createOpen, setCreateOpen] = useState(false);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Feature Flag Registry">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Platform Feature Flags Registry
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Authoritative catalog of runtime feature toggles, environment gates, and rollout statuses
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

        {error && <p role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}

        {!error && (
          <>
            <FeatureFlagsKpis stats={stats} loading={loading} />
            <FeatureFlagsTable
              features={features} environments={environments} loading={loading}
              search={search} onSearchChange={setSearch} category={category} onCategoryChange={setCategory}
              status={status} onStatusChange={setStatus} page={page} size={size} total={total}
              onPageChange={setPage} onSizeChange={setSize} onResetFilters={resetFilters}
              onToggle={toggle} onUpdate={update} onArchive={archive} onOpenCreate={() => setCreateOpen(true)}
            />
          </>
        )}

        <CreateFeatureFlagDrawer isOpen={createOpen} onClose={() => setCreateOpen(false)} onSubmit={create} environments={environments} features={features} />
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemFeaturesRegistryPage = SystemAdminFeaturesRegistryPage;
