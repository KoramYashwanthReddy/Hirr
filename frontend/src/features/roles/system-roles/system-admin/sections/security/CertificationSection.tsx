import React from 'react';
import { useCertification } from '../../hooks/useCertification';
import { IamGovernanceNavStrip } from '../../components/security/iam/IamGovernanceNavStrip';
import { CertificationDashboardCards } from '../../components/security/iam/CertificationDashboardCards';
import { CertificationCampaignCreateForm } from '../../components/security/iam/CertificationCampaignCreateForm';
import { CertificationCampaignsAndItemsPanel } from '../../components/security/iam/CertificationCampaignsAndItemsPanel';
import { CertificationHistoryDrawer } from '../../components/security/iam/CertificationHistoryDrawer';

interface Props {
  readOnly?: boolean;
}

export const CertificationSection: React.FC<Props> = ({ readOnly = false }) => {
  const {
    dashboard, campaigns, selectedCampaignId, items, history,
    tenantFilter, setTenantFilter, statusFilter, setStatusFilter, decisionFilter, setDecisionFilter,
    loading, busy, error, feedback, permissionDenied, loadAll,
    selectCampaign, createCampaign, launchCampaign, completeCampaign, decideItem, bulkDecide,
    inspectHistory, clearHistory,
  } = useCertification();

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold font-space-grotesk text-slate-900">Access Certification &amp; Reviews</h1>
          <p className="mt-1 text-xs text-slate-500">
            Periodic recertification campaigns with immutable snapshots, drift detection, and fail-closed remediation tracking.
          </p>
        </div>
        <div className="flex items-center gap-2 text-xs">
          <input
            type="number"
            min={1}
            placeholder="Tenant ID (optional)"
            aria-label="Filter by Tenant ID"
            value={tenantFilter ?? ''}
            onChange={(e) => setTenantFilter(e.target.value ? Number(e.target.value) : null)}
            className="w-40 rounded-xl border border-slate-200 bg-white px-3 py-1.5"
          />
          <button type="button" disabled={busy || loading} onClick={() => void loadAll()} className="rounded-xl border border-slate-200 bg-white px-3 py-1.5 font-semibold text-slate-700 hover:bg-slate-50">
            Refresh
          </button>
        </div>
      </div>

      <IamGovernanceNavStrip />

      {readOnly && (
        <div role="note" className="rounded-xl border border-blue-200 bg-blue-50 p-3 text-xs font-medium text-blue-900">
          Read-only oversight mode: Audit and Compliance roles can inspect certification campaigns, snapshot items, remediation states, and compliance history.
        </div>
      )}
      {permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs font-medium text-red-800">Access denied (403): Insufficient authority for this certification action.</div>}
      {error && !permissionDenied && <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">{error}</div>}
      {feedback && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs font-medium text-emerald-800">{feedback}</div>}

      <CertificationDashboardCards dashboard={dashboard} />
      <CertificationCampaignCreateForm busy={busy} readOnly={readOnly} onCreate={createCampaign} />
      <CertificationHistoryDrawer entries={history} onClose={clearHistory} />
      <CertificationCampaignsAndItemsPanel
        campaigns={campaigns}
        selectedCampaignId={selectedCampaignId}
        items={items}
        loading={loading}
        busy={busy}
        readOnly={readOnly}
        statusFilter={statusFilter}
        decisionFilter={decisionFilter}
        onStatusFilter={setStatusFilter}
        onDecisionFilter={setDecisionFilter}
        onSelectCampaign={selectCampaign}
        onLaunch={launchCampaign}
        onComplete={completeCampaign}
        onDecide={decideItem}
        onBulkDecide={bulkDecide}
        onHistory={inspectHistory}
      />
    </div>
  );
};
