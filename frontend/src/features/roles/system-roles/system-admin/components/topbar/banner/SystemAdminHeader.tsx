import React from 'react';
import { Users, RefreshCw, Building2, ShieldAlert } from 'lucide-react';
import { SystemAdminDashboardMetrics } from '../../../types/system-admin.types';
import { systemAdminStyles } from '../../../styles/system-admin.styles';

export interface SystemAdminHeaderProps {
  dashboardMetrics?: SystemAdminDashboardMetrics;
  isLoading: boolean;
  onRefresh: () => void;
  metrics?: unknown;
}

export const SystemAdminHeader: React.FC<SystemAdminHeaderProps> = ({
  dashboardMetrics,
  isLoading,
  onRefresh,
}) => {
  const usersCount = dashboardMetrics?.totalUsersCount ?? 0;
  const companiesCount = dashboardMetrics?.totalCompaniesCount ?? 0;
  const pendingCount = dashboardMetrics?.pendingVerificationsCount ?? 0;

  return (
    <div className={systemAdminStyles.headerBanner}>
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-blue-600">
            <Users className="w-4 h-4" />
            <span>Platform Directory &amp; Governance</span>
            <span className="text-slate-300">&bull;</span>
            <span className="text-slate-500">Role: SYSTEM_ADMIN</span>
          </div>

          <h1 className="text-2xl font-bold font-display tracking-tight text-slate-900 mt-1.5 flex items-center gap-3">
            <span>System Administration Command Center</span>
          </h1>

          <p className="text-xs text-slate-500 mt-1.5 max-w-2xl leading-relaxed font-medium">
            Centralized platform administration: User accounts, registered companies, verification queue, and multi-tenant workspaces.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3 self-end md:self-center">
          <div className="hidden sm:flex items-center gap-2 text-xs text-slate-700 bg-slate-50 px-3 py-1.5 rounded-lg border border-slate-200 font-semibold shadow-xs">
            <Building2 className="w-3.5 h-3.5 text-blue-600" />
            <span>{companiesCount.toLocaleString()} Companies</span>
          </div>

          <div className="hidden sm:flex items-center gap-2 text-xs text-slate-700 bg-slate-50 px-3 py-1.5 rounded-lg border border-slate-200 font-semibold shadow-xs">
            <ShieldAlert className="w-3.5 h-3.5 text-amber-600" />
            <span>{pendingCount} Pending Reviews</span>
          </div>

          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-semibold bg-blue-600 hover:bg-blue-700 text-white transition-all cursor-pointer disabled:opacity-50 shadow-xs shadow-blue-600/20"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-white ${isLoading ? 'animate-spin' : ''}`} />
            <span>{isLoading ? 'Syncing...' : 'Sync Directory'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};
