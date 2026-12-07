import React, { useEffect, useState } from 'react';
import { Play, RefreshCw } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyReferralGovernanceApi } from '../../api/company-referral-governance.api';
import {
  BudgetDiscrepancy,
  ReconciliationRun,
  ReconciliationSummary,
} from '../../types/company-referral-governance.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../index';

const DISCREPANCY_STATUSES = ['OPEN', 'UNDER_INVESTIGATION', 'ACKNOWLEDGED', 'RESOLVED'] as const;

export const BudgetReconciliationPanel: React.FC = () => {
  const [summary, setSummary] = useState<ReconciliationSummary | null>(null);
  const [runs, setRuns] = useState<ReconciliationRun[]>([]);
  const [discrepancies, setDiscrepancies] = useState<BudgetDiscrepancy[]>([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [sum, runList, discList] = await Promise.all([
        companyReferralGovernanceApi.getReconciliationSummary(),
        companyReferralGovernanceApi.getReconciliationRuns(),
        companyReferralGovernanceApi.getDiscrepancies(statusFilter || undefined),
      ]);
      setSummary(sum);
      setRuns(runList);
      setDiscrepancies(discList);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, [statusFilter]);

  const handleRunReconciliation = async () => {
    setBusy(true);
    setNotice(null);
    try {
      const run = await companyReferralGovernanceApi.initiateReconciliation();
      setNotice(`Reconciliation run ${run.reconciliationReference} completed (${run.status}).`);
      await load();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleUpdateDiscrepancy = async (id: number, nextStatus: string) => {
    setBusy(true);
    try {
      await companyReferralGovernanceApi.updateDiscrepancyStatus(id, nextStatus, `Updated to ${nextStatus} via Company Portal`);
      setNotice(`Discrepancy #${id} updated to ${nextStatus}.`);
      await load();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  if (loading && !summary) return <CompanyStateBanner variant="loading" title="Loading Budget Reconciliation" />;

  return (
    <div className="space-y-6">
      {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">{notice}</div>}
      {error && <CompanyStateBanner variant={error.status === 403 ? 'forbidden' : 'error'} title="Reconciliation error" message={error.message} correlationId={error.correlationId} onRetry={load} />}

      <div className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-4`}>
        <div>
          <h2 className="font-display text-base font-semibold">Budget & Ledger Reconciliation</h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Latest run: {summary?.latestRunAt || 'Never'} · Status: {summary?.latestRunStatus || '—'}</p>
        </div>
        <div className="flex items-center gap-2">
          <button type="button" disabled={busy} onClick={handleRunReconciliation} className={companyRoleStyles.primaryBtn}>
            <Play className="w-4 h-4" /> {busy ? 'Running...' : 'Run Reconciliation'}
          </button>
          <button type="button" disabled={loading} onClick={load} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
        </div>
      </div>

      {summary && (
        <CompanyStatGrid
          items={[
            { label: 'Total Runs', value: summary.totalRuns, tone: 'blue' },
            { label: 'Open Discrepancies', value: summary.openDiscrepanciesCount, tone: summary.openDiscrepanciesCount > 0 ? 'amber' : 'green' },
            { label: 'Critical Severity', value: summary.criticalDiscrepanciesCount, tone: summary.criticalDiscrepanciesCount > 0 ? 'red' : 'green' },
            { label: 'High Severity', value: summary.highDiscrepanciesCount },
          ]}
        />
      )}

      <div className="space-y-3">
        <div className="flex items-center justify-between gap-3">
          <h3 className="font-display text-sm font-semibold">Detected Discrepancies</h3>
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} className={`${companyRoleStyles.input} w-52`}>
            <option value="">All Investigation Statuses</option>
            {DISCREPANCY_STATUSES.map((s) => <option key={s} value={s}>{s.replace(/_/g, ' ')}</option>)}
          </select>
        </div>
        <CompanyDataTable<BudgetDiscrepancy>
          rows={discrepancies}
          getRowKey={(r) => r.discrepancyReference || r.id}
          emptyTitle="No budget discrepancies"
          emptyMessage="All funding accounts, campaign budgets, and ledger entries are reconciled."
          columns={[
            { key: 'ref', header: 'Reference', render: (r) => <span className="font-mono text-xs">{r.discrepancyReference}</span> },
            { key: 'cat', header: 'Category', render: (r) => r.category },
            { key: 'sev', header: 'Severity', render: (r) => <span className={companyRoleStyles.badge}>{r.severity}</span> },
            { key: 'diff', header: 'Variance', render: (r) => r.differenceAmount != null ? `${r.currency || ''} ${r.differenceAmount}` : '—' },
            {
              key: 'status',
              header: 'Investigation',
              render: (r) => (
                <select
                  aria-label={`Update status for ${r.discrepancyReference}`}
                  disabled={busy}
                  value={r.investigationStatus}
                  onChange={(e) => handleUpdateDiscrepancy(r.id, e.target.value)}
                  className={`${companyRoleStyles.input} py-1 text-xs w-44`}
                >
                  {DISCREPANCY_STATUSES.map((s) => <option key={s} value={s}>{s.replace(/_/g, ' ')}</option>)}
                </select>
              ),
            },
          ]}
        />
      </div>

      <div className="space-y-3">
        <h3 className="font-display text-sm font-semibold">Reconciliation Run History</h3>
        <CompanyDataTable<ReconciliationRun>
          rows={runs}
          getRowKey={(r) => r.reconciliationReference || r.id}
          emptyTitle="No reconciliation runs yet"
          emptyMessage="Trigger a reconciliation run to audit wallet, budget, and escrow consistency."
          columns={[
            { key: 'ref', header: 'Run Ref', render: (r) => <span className="font-mono text-xs">{r.reconciliationReference}</span> },
            { key: 'scope', header: 'Scope', render: (r) => r.reconciliationScope || 'COMPANY' },
            { key: 'examined', header: 'Examined', render: (r) => r.recordsExamined ?? 0 },
            { key: 'detected', header: 'Detected', render: (r) => r.discrepanciesDetected ?? 0 },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status}</span> },
            { key: 'started', header: 'Started', render: (r) => r.startedAt || '—' },
          ]}
        />
      </div>
    </div>
  );
};
