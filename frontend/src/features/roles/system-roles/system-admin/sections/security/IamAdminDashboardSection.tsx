import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { RefreshCw, ShieldAlert } from 'lucide-react';
import { useIamAdminDashboard } from '../../hooks/useIamAdminDashboard';
import { IamExecutiveOverviewCards } from '../../components/security/iam/IamExecutiveOverviewCards';
import { IamGovernanceOverviewPanel } from '../../components/security/iam/IamGovernanceOverviewPanel';
import { IamOperationalOverviewPanel } from '../../components/security/iam/IamOperationalOverviewPanel';
import { IamMigrationPreflightPanel } from '../../components/security/iam/IamMigrationPreflightPanel';

interface Props {
  activeRole: string;
}

export const IamAdminDashboardSection: React.FC<Props> = ({ activeRole }) => {
  const { dashboard, capabilities, loading, error, refresh } = useIamAdminDashboard();
  const [tab, setTab] = useState<'executive' | 'governance' | 'operational' | 'inventory'>('executive');

  const roleWorkspacePath =
    activeRole === 'SECURITY_ADMIN'
      ? '/security-admin/role-management'
      : activeRole === 'AUDIT_ADMIN'
        ? '/audit-admin/role-management'
        : activeRole === 'COMPLIANCE_ADMIN'
          ? '/compliance-admin/role-management'
          : activeRole === 'SUPER_ADMIN'
            ? '/super-admin/role-management'
            : '/system-admin/security/role-management';

  return (
    <section aria-labelledby="iam-command-center-heading" className="space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1
            id="iam-command-center-heading"
            className="text-xl font-bold font-space-grotesk tracking-tight text-slate-900 dark:text-white"
          >
            Enterprise IAM Command Center
          </h1>
          <p className="mt-1 text-xs text-slate-500">
            Centralized identity, role registry, governance, and operational readiness telemetry (Module 51)
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Link
            to={roleWorkspacePath}
            className="rounded-xl bg-blue-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-blue-700"
          >
            Open Role Management Workspace
          </Link>
          <button
            type="button"
            onClick={() => void refresh()}
            disabled={loading}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>
      </div>

      {capabilities?.readOnly && (
        <div className="flex items-center gap-2 rounded-xl border border-blue-200 bg-blue-50 px-4 py-2.5 text-xs text-blue-900 dark:border-blue-900 dark:bg-blue-950/30 dark:text-blue-200">
          <ShieldAlert className="h-4 w-4 shrink-0" aria-hidden="true" />
          <span>Read-only governance visibility active for {capabilities.role}. All mutations are disabled.</span>
        </div>
      )}

      {error && (
        <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-xs text-rose-800 dark:border-rose-900 dark:bg-rose-950/30 dark:text-rose-200">
          {error}
        </div>
      )}

      <div role="tablist" aria-label="IAM dashboard views" className="flex flex-wrap gap-2 border-b border-slate-200 pb-2 dark:border-slate-800">
        {(['executive', 'governance', 'operational', 'inventory'] as const).map((key) => (
          <button
            key={key}
            type="button"
            role="tab"
            aria-selected={tab === key}
            onClick={() => setTab(key)}
            className={`rounded-lg px-3 py-1.5 text-xs font-semibold capitalize transition-colors ${
              tab === key
                ? 'bg-slate-900 text-white dark:bg-blue-600'
                : 'text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800'
            }`}
          >
            {key === 'inventory' ? 'Role inventory' : `${key} Overview`}
          </button>
        ))}
      </div>

      {loading && !dashboard ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-xs text-slate-500 dark:border-slate-800 dark:bg-slate-900">
          Loading authoritative IAM telemetry...
        </div>
      ) : dashboard ? (
        <>
          {tab === 'executive' && <IamExecutiveOverviewCards executive={dashboard.executive} />}
          {tab === 'governance' && <IamGovernanceOverviewPanel governance={dashboard.governance} />}
          {tab === 'operational' && <IamOperationalOverviewPanel operational={dashboard.operational} />}
        </>
      ) : null}
      {tab === 'inventory' && <IamMigrationPreflightPanel />}
    </section>
  );
};
