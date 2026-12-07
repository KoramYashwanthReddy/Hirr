import React, { useEffect, useState } from 'react';
import { PauseCircle, PlayCircle, RotateCcw, XCircle } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyReferralFundingApi } from '../../api/company-referral-funding.api';
import { companyReferralGovernanceApi } from '../../api/company-referral-governance.api';
import { ReferralCampaignSummary } from '../../types/company-referral-finance.types';
import {
  BudgetRecoveryRecord,
  RecoverableBudget,
} from '../../types/company-referral-governance.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../index';
import { ReferralCampaignToolbar } from './ReferralCampaignToolbar';

export const CampaignRecoveryPanel: React.FC = () => {
  const [campaigns, setCampaigns] = useState<ReferralCampaignSummary[]>([]);
  const [selectedId, setSelectedId] = useState<number | undefined>();
  const [recoverable, setRecoverable] = useState<RecoverableBudget | null>(null);
  const [recoveries, setRecoveries] = useState<BudgetRecoveryRecord[]>([]);
  const [actionReason, setActionReason] = useState('');
  const [recoverAmount, setRecoverAmount] = useState('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadCampaignRecovery = async (campaignId: number) => {
    setLoading(true);
    setError(null);
    try {
      const [rec, hist] = await Promise.all([
        companyReferralGovernanceApi.getRecoverableBudget(campaignId),
        companyReferralGovernanceApi.getBudgetRecoveries(campaignId),
      ]);
      setRecoverable(rec);
      setRecoveries(hist);
      setRecoverAmount(rec.recoverableAmount ? String(rec.recoverableAmount) : '');
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void companyReferralFundingApi.listCampaigns()
      .then((list) => {
        setCampaigns(list);
        const first = list[0]?.id;
        if (first) {
          setSelectedId(first);
          return loadCampaignRecovery(first);
        }
        setLoading(false);
      })
      .catch((err) => { setError(err as CompanyApiError); setLoading(false); });
  }, []);

  const runLifecycle = async (action: 'suspend' | 'resume' | 'cancel' | 'recover') => {
    if (!selectedId) return;
    const reason = actionReason.trim() || 'Administrative action via Company Owner portal';
    if ((action === 'suspend' || action === 'cancel') && reason.length < 5) {
      setError({ status: 400, message: 'Please provide a reason of at least 5 characters.' });
      return;
    }
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      if (action === 'suspend') await companyReferralGovernanceApi.suspendCampaign(selectedId, 'ADMINISTRATIVE_HOLD', reason);
      else if (action === 'resume') await companyReferralGovernanceApi.resumeCampaign(selectedId);
      else if (action === 'cancel') await companyReferralGovernanceApi.cancelCampaign(selectedId, 'STRATEGY_SHIFT', reason);
      else await companyReferralGovernanceApi.recoverUnusedBudget(selectedId, { amount: recoverAmount ? Number(recoverAmount) : undefined, notes: reason });
      setNotice(`Campaign ${action} completed successfully.`);
      setActionReason('');
      await loadCampaignRecovery(selectedId);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const cur = recoverable?.currency || '';
  const fmt = (v?: number) => `${cur ? `${cur} ` : ''}${Number(v ?? 0).toLocaleString()}`;

  return (
    <div className="space-y-6">
      {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">{notice}</div>}
      {error && <CompanyStateBanner variant={error.status === 403 ? 'forbidden' : 'error'} title="Campaign recovery error" message={error.message} correlationId={error.correlationId} />}

      <ReferralCampaignToolbar
        title="Campaign Suspension & Budget Recovery"
        subtitle="Suspend, resume, cancel campaigns and claw back uncommitted funds to the company wallet."
        campaigns={campaigns}
        selectedCampaignId={selectedId}
        onSelectCampaign={(id) => { setSelectedId(id); void loadCampaignRecovery(id); }}
        onRefresh={() => selectedId && void loadCampaignRecovery(selectedId)}
        loading={loading}
      />

      {recoverable && (
        <>
          <CompanyStatGrid
            items={[
              { label: 'Campaign Status', value: recoverable.campaignStatus },
              { label: 'Allocated Budget', value: fmt(recoverable.allocatedBudget), tone: 'blue' },
              { label: 'Active Reservations', value: `${recoverable.activeReservationCount} (${fmt(recoverable.reservedAmount)})`, tone: 'amber' },
              { label: 'Recoverable Amount', value: fmt(recoverable.recoverableAmount), tone: recoverable.isEligibleForRecovery ? 'green' : 'default' },
            ]}
          />

          <div className={`${companyRoleStyles.card} space-y-4`}>
            {!recoverable.isEligibleForRecovery && recoverable.ineligibilityReason && (
              <p className="text-xs text-amber-700 dark:text-amber-300">{recoverable.ineligibilityReason}</p>
            )}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs font-medium mb-1">Action Reason / Audit Note</label>
                <input value={actionReason} onChange={(e) => setActionReason(e.target.value)} placeholder="Minimum 5 chars for suspend/cancel" className={companyRoleStyles.input} />
              </div>
              <div>
                <label className="block text-xs font-medium mb-1">Recovery Amount ({cur})</label>
                <input type="number" min={0.01} step="0.01" value={recoverAmount} onChange={(e) => setRecoverAmount(e.target.value)} className={companyRoleStyles.input} />
              </div>
            </div>
            <div className="flex flex-wrap gap-2">
              <button type="button" disabled={busy} onClick={() => runLifecycle('suspend')} className={companyRoleStyles.secondaryBtn}><PauseCircle className="w-4 h-4" /> Suspend</button>
              <button type="button" disabled={busy} onClick={() => runLifecycle('resume')} className={companyRoleStyles.secondaryBtn}><PlayCircle className="w-4 h-4" /> Resume</button>
              <button type="button" disabled={busy} onClick={() => runLifecycle('cancel')} className="inline-flex items-center justify-center gap-2 px-3.5 py-2 rounded-lg text-sm font-medium bg-red-600 hover:bg-red-700 text-white transition-colors disabled:opacity-50 cursor-pointer"><XCircle className="w-4 h-4" /> Cancel Campaign</button>
              <button type="button" disabled={busy || !recoverable.isEligibleForRecovery} onClick={() => runLifecycle('recover')} className={companyRoleStyles.primaryBtn}><RotateCcw className="w-4 h-4" /> Recover Unused Budget</button>
            </div>
          </div>

          <CompanyDataTable<BudgetRecoveryRecord>
            rows={recoveries}
            getRowKey={(r) => r.recoveryReference || r.id}
            emptyTitle="No budget recovery executions"
            emptyMessage="Recovered funds returned to the company referral wallet will appear here."
            columns={[
              { key: 'ref', header: 'Recovery Ref', render: (r) => <span className="font-mono text-xs">{r.recoveryReference}</span> },
              { key: 'amount', header: 'Recovered', render: (r) => `${r.currency} ${Number(r.recoveredAmount).toLocaleString()}` },
              { key: 'prev', header: 'Prev -> New Budget', render: (r) => `${r.previousAllocatedBudget} → ${r.newAllocatedBudget}` },
              { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.recoveryStatus}</span> },
              { key: 'date', header: 'Date', render: (r) => r.createdAt || '—' },
            ]}
          />
        </>
      )}
    </div>
  );
};
