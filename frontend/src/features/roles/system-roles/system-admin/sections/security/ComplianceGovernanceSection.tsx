import React from 'react';
import { ComplianceControlsAndEvidenceTable } from '../../components/security/iam/ComplianceControlsAndEvidenceTable';
import { ComplianceDashboardCards } from '../../components/security/iam/ComplianceDashboardCards';
import { ComplianceHistoryDrawer } from '../../components/security/iam/ComplianceHistoryDrawer';
import { CompliancePoliciesAndControlsPanel } from '../../components/security/iam/CompliancePoliciesAndControlsPanel';
import { useComplianceGovernance } from '../../hooks/useComplianceGovernance';
import type { FrameworkCode, ImplementationState } from '../../types/compliance-governance.types';

interface Props {
  readOnly?: boolean;
}

export const ComplianceGovernanceSection: React.FC<Props> = ({ readOnly = false }) => {
  const {
    tenantId, setTenantId, frameworkFilter, setFrameworkFilter, stateFilter, setStateFilter,
    dashboard, policies, controls, evidence, selectedControl, setSelectedControl, history,
    exportNotice, loading, busy, error, reload, openControlHistory, exportControlPackage,
    createPolicy, approvePolicy, createControl, collectEvidence, validateEvidence, toggleLegalHold, assessControl,
  } = useComplianceGovernance();

  return (
    <section aria-labelledby="compliance-governance-heading" className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 id="compliance-governance-heading" className="text-lg font-semibold text-slate-900 dark:text-white">
            Enterprise Compliance Governance (Module 49)
          </h2>
          <p className="text-xs text-slate-500 dark:text-slate-400">
            Regulatory framework mappings, tamper-evident evidence, independent assessments, and audit readiness.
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
            value={frameworkFilter ?? ''}
            onChange={(e) => setFrameworkFilter((e.target.value || undefined) as FrameworkCode | undefined)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="">All Frameworks</option>
            <option value="ISO_27001">ISO_27001</option>
            <option value="SOC_2">SOC_2</option>
            <option value="GDPR">GDPR</option>
            <option value="DPDP_ACT">DPDP_ACT</option>
            <option value="CUSTOM">CUSTOM</option>
          </select>
          <select
            value={stateFilter ?? ''}
            onChange={(e) => setStateFilter((e.target.value || undefined) as ImplementationState | undefined)}
            className="rounded-lg border border-slate-300 px-2.5 py-1.5 dark:border-slate-700 dark:bg-slate-950"
          >
            <option value="">All States</option>
            <option value="CONFIGURED">CONFIGURED</option>
            <option value="IMPLEMENTED">IMPLEMENTED</option>
            <option value="VERIFIED">VERIFIED</option>
            <option value="UNVERIFIED">UNVERIFIED</option>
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
          Read-Only Audit View: policy, control, evidence, and assessment mutations are disabled.
        </div>
      )}

      {exportNotice && (
        <div className="rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-2 text-xs text-emerald-900 dark:border-emerald-900/50 dark:bg-emerald-950/40 dark:text-emerald-200">
          {exportNotice}
        </div>
      )}

      {error && (
        <div className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-2 text-xs text-rose-800 dark:border-rose-900/50 dark:bg-rose-950/40 dark:text-rose-200">
          {error}
        </div>
      )}

      {loading ? (
        <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500 dark:border-slate-800 dark:bg-slate-900">
          Loading compliance governance data...
        </div>
      ) : (
        <>
          <ComplianceDashboardCards dashboard={dashboard} />
          <CompliancePoliciesAndControlsPanel
            policies={policies}
            busy={busy}
            readOnly={readOnly}
            onCreatePolicy={createPolicy}
            onApprovePolicy={approvePolicy}
            onCreateControl={createControl}
          />
          <ComplianceHistoryDrawer
            control={selectedControl}
            history={history}
            onClose={() => setSelectedControl(null)}
          />
          <ComplianceControlsAndEvidenceTable
            controls={controls}
            evidence={evidence}
            busy={busy}
            readOnly={readOnly}
            onCollectEvidence={collectEvidence}
            onValidateEvidence={validateEvidence}
            onToggleLegalHold={toggleLegalHold}
            onAssessControl={assessControl}
            onExportPackage={exportControlPackage}
            onSelectHistory={(c) => void openControlHistory(c)}
          />
        </>
      )}
    </section>
  );
};
