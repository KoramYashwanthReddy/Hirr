import React from 'react';
import { AccessRiskDashboardCards } from '../../components/security/iam/AccessRiskDashboardCards';
import { AccessRiskFindingsTable } from '../../components/security/iam/AccessRiskFindingsTable';
import { AccessRiskHistoryDrawer } from '../../components/security/iam/AccessRiskHistoryDrawer';
import { AccessRiskPolicyAndScanPanel } from '../../components/security/iam/AccessRiskPolicyAndScanPanel';
import { AuthorizationActivityPanel } from '../../components/security/iam/AuthorizationActivityPanel';
import { useAccessRisk } from '../../hooks/useAccessRisk';
import type { FindingStatus, RiskCategory } from '../../types/access-risk.types';

interface Props {
  readOnly?: boolean;
}

export const AccessRiskSection: React.FC<Props> = ({ readOnly = false }) => {
  const {
    tenantId,
    setTenantId,
    statusFilter,
    setStatusFilter,
    categoryFilter,
    setCategoryFilter,
    dashboard,
    policies,
    scans,
    findings,
    selectedFinding,
    setSelectedFinding,
    history,
    loading,
    busy,
    error,
    reload,
    openHistory,
    createPolicy,
    runScan,
    actOnFinding,
  } = useAccessRisk();

  return (
    <section aria-labelledby="access-risk-heading" className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 id="access-risk-heading" className="text-lg font-semibold text-slate-900 dark:text-white">
            Access-Risk Detection & Remediation (Module 48)
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400">
            Evidence-backed privilege risk scanning, telemetry separation, and maker-checker remediation.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-xs">
          <input
            type="number"
            placeholder="Filter Tenant ID"
            value={tenantId ?? ''}
            onChange={(e) => setTenantId(e.target.value ? Number(e.target.value) : undefined)}
            className="w-32 rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
          />
          <select
            value={statusFilter ?? ''}
            onChange={(e) => setStatusFilter((e.target.value || undefined) as FindingStatus | undefined)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="">All Statuses</option>
            <option value="SUSPECTED">SUSPECTED</option>
            <option value="VERIFIED">VERIFIED</option>
            <option value="INVESTIGATING">INVESTIGATING</option>
            <option value="REMEDIATION_PENDING">REMEDIATION_PENDING</option>
            <option value="REMEDIATION_APPROVED">REMEDIATION_APPROVED</option>
            <option value="REMEDIATION_BLOCKED">REMEDIATION_BLOCKED</option>
            <option value="REMEDIATED">REMEDIATED</option>
            <option value="RESOLVED_FALSE_POSITIVE">RESOLVED_FALSE_POSITIVE</option>
            <option value="REOPENED">REOPENED</option>
          </select>
          <select
            value={categoryFilter ?? ''}
            onChange={(e) => setCategoryFilter((e.target.value || undefined) as RiskCategory | undefined)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="">All Categories</option>
            <option value="EXCESSIVE_PRIVILEGE">EXCESSIVE_PRIVILEGE</option>
            <option value="UNUSED_PERMISSION">UNUSED_PERMISSION</option>
            <option value="INACTIVE_ACCOUNT">INACTIVE_ACCOUNT</option>
            <option value="ORPHANED_ASSIGNMENT">ORPHANED_ASSIGNMENT</option>
            <option value="TERMINATED_MEMBERSHIP">TERMINATED_MEMBERSHIP</option>
            <option value="PRIVILEGE_ACCUMULATION">PRIVILEGE_ACCUMULATION</option>
            <option value="UNNECESSARY_PRIVILEGED">UNNECESSARY_PRIVILEGED</option>
            <option value="EXPIRED_STALE_AUTHORITY">EXPIRED_STALE_AUTHORITY</option>
          </select>
          <button
            type="button"
            onClick={() => void reload()}
            className="rounded-lg border border-slate-300 px-3 py-1.5 font-medium hover:bg-slate-50 dark:border-slate-700 dark:hover:bg-slate-800"
          >
            Refresh
          </button>
        </div>
      </div>

      {readOnly && (
        <div className="rounded-lg border border-blue-200 bg-blue-50 px-4 py-2 text-xs text-blue-900 dark:border-blue-900/50 dark:bg-blue-950/40 dark:text-blue-200">
          Read-Only Audit/Compliance View: policy creation, scans, and remediation mutations are disabled.
        </div>
      )}

      <AuthorizationActivityPanel companyId={tenantId} />

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-2 text-xs text-rose-800 dark:border-rose-900/50 dark:bg-rose-950/40 dark:text-rose-200">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
          Loading access-risk governance telemetry...
        </div>
      ) : (
        <>
          <AccessRiskDashboardCards dashboard={dashboard} />
          <AccessRiskPolicyAndScanPanel
            policies={policies}
            scans={scans}
            busy={busy}
            readOnly={readOnly}
            onCreatePolicy={createPolicy}
            onRunScan={runScan}
          />
          <AccessRiskHistoryDrawer
            finding={selectedFinding}
            history={history}
            onClose={() => setSelectedFinding(null)}
          />
          <AccessRiskFindingsTable
            findings={findings}
            busy={busy}
            readOnly={readOnly}
            onSelectHistory={(f) => void openHistory(f)}
            onAction={actOnFinding}
          />
        </>
      )}
    </section>
  );
};
