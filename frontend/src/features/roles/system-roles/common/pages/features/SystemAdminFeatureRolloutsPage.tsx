import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { RolloutStatsCards } from '../../../system-admin/components/features/rollouts/RolloutStatsCards';
import { RolloutsTable } from '../../../system-admin/components/features/rollouts/RolloutsTable';
import { useFeatureRollouts } from '../../../system-admin/hooks/useSystemAdminFeaturesSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminFeatureRolloutsPageProps {
  activeRole?: string;
}

export const SystemAdminFeatureRolloutsPage: React.FC<SystemAdminFeatureRolloutsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    rollouts, stats, loading, error, search, setSearch, status, setStatus,
    rolloutUnit, setRolloutUnit, page, setPage, total,
    refresh, updateStatus, create, update,
  } = useFeatureRollouts();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Progressive Rollouts">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Progressive Canary Rollouts
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Percentage-based dynamic traffic allocation, automated staging, and emergency kill-switches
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
          <>
            <RolloutStatsCards stats={stats} loading={loading} />
            <RolloutsTable
              rollouts={rollouts} loading={loading}
              search={search} onSearchChange={setSearch}
              status={status} onStatusChange={setStatus}
              rolloutUnit={rolloutUnit} onRolloutUnitChange={setRolloutUnit}
              page={page} total={total} onPageChange={setPage}
              onUpdateStatus={updateStatus} onCreate={create} onUpdate={update}
            />
          </>
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemFeatureRolloutsPage = SystemAdminFeatureRolloutsPage;
