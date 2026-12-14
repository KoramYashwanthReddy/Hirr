import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { FeatureSchedulesTable } from '../../../system-admin/components/features/schedules/FeatureSchedulesTable';
import { useFeatureSchedules } from '../../../system-admin/hooks/useSystemAdminFeaturesSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminFeatureSchedulesPageProps {
  activeRole?: string;
}

export const SystemAdminFeatureSchedulesPage: React.FC<SystemAdminFeatureSchedulesPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    schedules, stats, loading, error, search, setSearch, status, setStatus,
    operationType, setOperationType, page, setPage, total,
    refresh, create, update, cancel, retry,
  } = useFeatureSchedules();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Scheduled Releases">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Automated Feature Schedules
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Time-based automated flag activation, deprecation, and scheduled percentage adjustments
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
          <FeatureSchedulesTable
            schedules={schedules} stats={stats} loading={loading}
            search={search} onSearchChange={setSearch}
            status={status} onStatusChange={setStatus}
            operationType={operationType} onOperationTypeChange={setOperationType}
            page={page} total={total} onPageChange={setPage}
            onCreate={create} onUpdate={update} onCancel={cancel} onRetry={retry}
          />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemFeatureSchedulesPage = SystemAdminFeatureSchedulesPage;
