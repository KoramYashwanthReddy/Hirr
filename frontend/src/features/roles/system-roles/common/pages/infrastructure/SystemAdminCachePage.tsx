import React from 'react';
import { useSystemAdminCache } from '../../../system-admin/hooks/useSystemAdminCache';
import { CacheStatsCard } from '../../../system-admin/components/infrastructure/CacheStatsCard';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { systemAdminStyles } from '../../../system-admin/styles/system-admin.styles';
import { SystemAdminFooterSection } from '../../../system-admin/sections';
import { CheckCircle2 } from 'lucide-react';

export interface SystemAdminCachePageProps {
  activeRole?: string;
}

export const SystemAdminCachePage: React.FC<SystemAdminCachePageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
}) => {
  const { metrics, policies, invalidations, loading, busy, error, actionSuccess, clearSuccess, refresh, evict } = useSystemAdminCache();

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Distributed Cache">
      <main className={systemAdminStyles.main}>
        {actionSuccess && (
          <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2"><CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" /><span>{actionSuccess}</span></div>
            <button type="button" onClick={clearSuccess} className="text-[11px] font-bold text-emerald-700 hover:underline">Dismiss</button>
          </div>
        )}
        <div>
          <h1 className="text-xl font-bold text-slate-900 tracking-tight">Distributed Cache Operations</h1>
          <p className="text-xs text-slate-500 mt-0.5">Recorded cache requests, namespace policies, invalidation history, and company scoped eviction.</p>
        </div>
        {loading ? (
          <div className="p-12 text-center text-slate-400 bg-white rounded-2xl border border-slate-200">
            <div className="w-8 h-8 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mx-auto mb-2" />
            Loading Redis telemetry...
          </div>
        ) : error ? (
          <div className="p-6 bg-rose-50 text-rose-700 rounded-2xl border border-rose-200 text-xs">{error}</div>
        ) : (
          metrics ? <CacheStatsCard metrics={metrics} policies={policies} invalidations={invalidations} busy={busy} onEvict={evict} onRefresh={() => void refresh()} /> : <p>No cache metrics available.</p>
        )}
        <SystemAdminFooterSection />
      </main>
    </AdminConsoleLayout>
  );
};

export const SystemCachePage = SystemAdminCachePage;
