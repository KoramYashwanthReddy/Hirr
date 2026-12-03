import React from 'react';
import { RemediationAndExceptionForms } from '../../components/security/iam/RemediationAndExceptionForms';
import { RemediationCasesAndExceptionsTable } from '../../components/security/iam/RemediationCasesAndExceptionsTable';
import { RemediationDashboardCards } from '../../components/security/iam/RemediationDashboardCards';
import { RemediationHistoryDrawer } from '../../components/security/iam/RemediationHistoryDrawer';
import { useRemediationGovernance } from '../../hooks/useRemediationGovernance';
import type { RemediationCaseStatus } from '../../types/remediation-governance.types';

interface Props {
  readOnly?: boolean;
}

export const RemediationGovernanceSection: React.FC<Props> = ({ readOnly = false }) => {
  const {
    tenantId, setTenantId, caseStatusFilter, setCaseStatusFilter,
    dashboard, cases, exceptions, acceptances, selectedCase, setSelectedCase, history,
    loading, busy, error, reload, openHistory, createCase, actOnCase,
    requestException, decideException, revokeException, decideRiskAcceptance,
  } = useRemediationGovernance();

  return (
    <section aria-labelledby="remediation-governance-heading" className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 id="remediation-governance-heading" className="text-lg font-semibold text-slate-900 dark:text-white">
            Access Remediation, Exceptions & Risk Acceptance (Module 50)
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400">
            Corrective action governance, time-bound policy exceptions, compensating controls, and independent verification.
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
            value={caseStatusFilter ?? ''}
            onChange={(e) => setCaseStatusFilter((e.target.value || undefined) as RemediationCaseStatus | undefined)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="">All Case Statuses</option>
            <option value="OPEN">OPEN</option>
            <option value="PLAN_SUBMITTED">PLAN_SUBMITTED</option>
            <option value="PLAN_APPROVED">PLAN_APPROVED</option>
            <option value="EXECUTED">EXECUTED</option>
            <option value="VERIFIED_CLOSED">VERIFIED_CLOSED</option>
            <option value="ESCALATED">ESCALATED</option>
            <option value="REOPENED">REOPENED</option>
          </select>
          <button
            type="button"
            onClick={() => void reload()}
            className="rounded-lg border border-slate-300 px-3 py-1.5 font-medium hover:bg-slate-50 dark:border-slate-700"
          >
            Refresh
          </button>
        </div>
      </div>

      {readOnly && (
        <div className="rounded-lg border border-blue-200 bg-blue-50 px-4 py-2 text-xs text-blue-900 dark:border-blue-900/50 dark:bg-blue-950/40 dark:text-blue-200">
          Read-Only Audit/Compliance View: remediation execution, exception approvals, and risk acceptances are disabled.
        </div>
      )}

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-2 text-xs text-rose-800 dark:border-rose-900/50 dark:bg-rose-950/40 dark:text-rose-200">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
          Loading remediation and exception governance data...
        </div>
      ) : (
        <>
          <RemediationDashboardCards dashboard={dashboard} />
          <RemediationAndExceptionForms
            busy={busy}
            readOnly={readOnly}
            onCreateCase={createCase}
            onRequestException={requestException}
          />
          <RemediationHistoryDrawer
            remediationCase={selectedCase}
            history={history}
            onClose={() => setSelectedCase(null)}
          />
          <RemediationCasesAndExceptionsTable
            cases={cases}
            exceptions={exceptions}
            acceptances={acceptances}
            busy={busy}
            readOnly={readOnly}
            onActOnCase={actOnCase}
            onDecideException={decideException}
            onRevokeException={revokeException}
            onDecideRiskAcceptance={decideRiskAcceptance}
            onSelectHistory={(c) => void openHistory(c)}
          />
        </>
      )}
    </section>
  );
};
