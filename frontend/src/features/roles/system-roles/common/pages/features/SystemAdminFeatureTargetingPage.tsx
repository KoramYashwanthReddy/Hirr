import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { TargetingRulesTable } from '../../../system-admin/components/features/targeting/TargetingRulesTable';
import { useFeatureTargetingRules } from '../../../system-admin/hooks/useSystemAdminFeaturesSuite';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { RefreshCw } from 'lucide-react';

export interface SystemAdminFeatureTargetingPageProps {
  activeRole?: string;
}

export const SystemAdminFeatureTargetingPage: React.FC<SystemAdminFeatureTargetingPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const {
    rules, features, environments, selectedFeatureId, setSelectedFeatureId,
    selectedEnvironmentId, setSelectedEnvironmentId, loading, error,
    refresh, create, update, toggleStatus, archive,
  } = useFeatureTargetingRules();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Targeting Rules">
      <main className={systemAdminStyles.main}>
        <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900">
              Attribute Targeting Rules
            </h1>
            <p className="text-xs text-slate-500 mt-1">
              Granular conditional logic matching user roles, company tiers, regions, and custom JSON attributes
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
          <TargetingRulesTable
            rules={rules} loading={loading}
            onCreate={create} onUpdate={update} onToggleStatus={toggleStatus} onArchive={archive}
            features={features} environments={environments}
            selectedFeatureId={selectedFeatureId} onSelectFeatureId={setSelectedFeatureId}
            selectedEnvironmentId={selectedEnvironmentId} onSelectEnvironmentId={setSelectedEnvironmentId}
          />
        )}

        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemFeatureTargetingPage = SystemAdminFeatureTargetingPage;
