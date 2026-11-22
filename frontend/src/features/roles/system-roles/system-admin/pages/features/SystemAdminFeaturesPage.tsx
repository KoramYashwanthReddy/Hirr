import React from 'react';
import { useSystemAdminFeatures } from '../../hooks/useSystemAdminFeatures';
import { FeatureFlagsTable } from '../../components/features/FeatureFlagsTable';
import { AdminConsoleLayout } from '../../../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../sections';
import { CheckCircle2 } from 'lucide-react';

export const SystemAdminFeaturesPage: React.FC = () => {
  const { features, loading, error, actionSuccess, clearSuccess, refresh, toggleFeature } = useSystemAdminFeatures();

  return (
    <AdminConsoleLayout activeRole="SYSTEM_ADMIN" pageTitle="Feature Flags">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2"><CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" /><span>{actionSuccess}</span></div>
            <button type="button" onClick={clearSuccess} className="text-[11px] font-bold text-emerald-700 hover:underline">Dismiss</button>
          </div>
        )}
        <div>
          <h1 className="text-xl font-bold text-slate-900 tracking-tight">Platform Feature Flags &amp; Canary Rollouts</h1>
          <p className="text-xs text-slate-500 mt-0.5">Toggle runtime platform capabilities, progressive delivery rollouts, and kill-switches.</p>
        </div>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading feature flags...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          <FeatureFlagsTable features={features} onToggle={toggleFeature} onRefresh={refresh} />
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};
