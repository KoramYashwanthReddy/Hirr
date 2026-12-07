import React, { useEffect, useState } from 'react';
import { Lock, Plus, Unlock } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyReferralFundingApi } from '../../api/company-referral-funding.api';
import {
  CampaignBudget,
  CampaignBudgetAllocation,
  ReferralCampaignSummary,
  ReferralFinancialLimits,
} from '../../types/company-referral-finance.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../index';
import { ReferralCampaignToolbar } from './ReferralCampaignToolbar';

export const CampaignBudgetPanel: React.FC = () => {
  const [campaigns, setCampaigns] = useState<ReferralCampaignSummary[]>([]);
  const [selectedId, setSelectedId] = useState<number | undefined>();
  const [budget, setBudget] = useState<CampaignBudget | null>(null);
  const [allocations, setAllocations] = useState<CampaignBudgetAllocation[]>([]);
  const [limits, setLimits] = useState<ReferralFinancialLimits | null>(null);
  const [allocAmount, setAllocAmount] = useState('1000');
  const [allocNotes, setAllocNotes] = useState('');
  const [monthlyCap, setMonthlyCap] = useState('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadBase = async () => {
    setLoading(true);
    setError(null);
    try {
      const [campList, lim] = await Promise.all([
        companyReferralFundingApi.listCampaigns(),
        companyReferralFundingApi.getFinancialLimits(),
      ]);
      setCampaigns(campList);
      setLimits(lim);
      setMonthlyCap(lim.maxMonthlySpend != null ? String(lim.maxMonthlySpend) : '');
      const cid = selectedId ?? campList[0]?.id;
      if (cid) {
        setSelectedId(cid);
        const [b, a] = await Promise.all([
          companyReferralFundingApi.getCampaignBudget(cid),
          companyReferralFundingApi.getCampaignAllocations(cid),
        ]);
        setBudget(b);
        setAllocations(a);
      }
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void loadBase(); }, []);

  const handleSelectCampaign = async (id: number) => {
    setSelectedId(id);
    setLoading(true);
    try {
      const [b, a] = await Promise.all([
        companyReferralFundingApi.getCampaignBudget(id),
        companyReferralFundingApi.getCampaignAllocations(id),
      ]);
      setBudget(b);
      setAllocations(a);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  const handleAllocate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedId) return;
    setBusy(true);
    setNotice(null);
    try {
      await companyReferralFundingApi.allocateCampaignBudget(selectedId, {
        amount: Number(allocAmount),
        currency: budget?.currency || limits?.currency,
        notes: allocNotes.trim() || undefined,
      });
      setAllocNotes('');
      setNotice('Budget allocated from company referral funding.');
      await handleSelectCampaign(selectedId);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleSaveLimits = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!limits) return;
    setBusy(true);
    try {
      const updated = await companyReferralFundingApi.configureFinancialLimits({
        currency: limits.currency,
        maxMonthlySpend: monthlyCap ? Number(monthlyCap) : undefined,
        maxIndividualReservation: limits.maxIndividualReservation,
        maxOutstandingReservationsAmount: limits.maxOutstandingReservationsAmount,
      });
      setLimits(updated);
      setNotice('Company financial limits updated.');
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleToggleLock = async () => {
    if (!limits) return;
    setBusy(true);
    try {
      const updated = await companyReferralFundingApi.setFinancialLock(
        !limits.isFinancialLocked,
        !limits.isFinancialLocked ? 'Locked by Company Owner' : 'Unlocked by Company Owner',
      );
      setLimits(updated);
      setNotice(updated.isFinancialLocked ? 'Financial lock enabled.' : 'Financial lock released.');
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  if (loading && !limits && campaigns.length === 0) return <CompanyStateBanner variant="loading" title="Loading Campaign Budgets & Limits" />;
  const cur = budget?.currency || limits?.currency || '';
  const fmt = (v?: number) => `${cur ? `${cur} ` : ''}${Number(v ?? 0).toLocaleString()}`;

  return (
    <div className="space-y-6">
      {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">{notice}</div>}
      {error && <CompanyStateBanner variant={error.status === 403 ? 'forbidden' : 'error'} title="Budget operation error" message={error.message} correlationId={error.correlationId} onRetry={loadBase} />}

      {limits && (
        <form onSubmit={handleSaveLimits} className={`${companyRoleStyles.card} flex flex-wrap items-end justify-between gap-4`}>
          <div>
            <h3 className="font-display text-sm font-semibold">Company Financial Guardrails ({limits.currency})</h3>
            <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Current monthly spend: {fmt(limits.currentMonthlySpend)} · Lock status: {limits.isFinancialLocked ? 'LOCKED' : 'OPEN'}</p>
          </div>
          <div className="flex flex-wrap items-end gap-3">
            <div>
              <label className="block text-xs font-medium mb-1">Max Monthly Spend</label>
              <input type="number" min={0} step="0.01" value={monthlyCap} onChange={(e) => setMonthlyCap(e.target.value)} className={`${companyRoleStyles.input} w-44`} />
            </div>
            <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}>Save Limit</button>
            <button type="button" disabled={busy} onClick={handleToggleLock} className={companyRoleStyles.secondaryBtn}>
              {limits.isFinancialLocked ? <><Unlock className="w-4 h-4" /> Unlock Spend</> : <><Lock className="w-4 h-4" /> Lock Spend</>}
            </button>
          </div>
        </form>
      )}

      <ReferralCampaignToolbar
        title="Campaign Budget & Reservations"
        subtitle="Allocate referral funding and monitor campaign burn."
        campaigns={campaigns}
        selectedCampaignId={selectedId}
        onSelectCampaign={handleSelectCampaign}
        onRefresh={() => (selectedId ? handleSelectCampaign(selectedId) : loadBase())}
        loading={loading}
      />

      {budget && (
        <>
          <CompanyStatGrid
            items={[
              { label: 'Allocated Budget', value: fmt(budget.allocatedBudget), tone: 'blue' },
              { label: 'Reserved Obligations', value: fmt(budget.reservedAmount), tone: 'amber' },
              { label: 'Consumed', value: fmt(budget.consumedAmount) },
              { label: 'Available Budget', value: fmt(budget.availableBudget), tone: budget.isExhausted ? 'red' : 'green' },
            ]}
          />

          <form onSubmit={handleAllocate} className={`${companyRoleStyles.card} grid grid-cols-1 sm:grid-cols-3 gap-4 items-end`}>
            <div>
              <label className="block text-xs font-medium mb-1">Allocate Additional Budget ({cur})</label>
              <input type="number" min={1} step="0.01" required value={allocAmount} onChange={(e) => setAllocAmount(e.target.value)} className={companyRoleStyles.input} />
            </div>
            <div>
              <label className="block text-xs font-medium mb-1">Allocation Notes</label>
              <input value={allocNotes} onChange={(e) => setAllocNotes(e.target.value)} placeholder="Q4 expansion or top-up" className={companyRoleStyles.input} />
            </div>
            <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}><Plus className="w-4 h-4" /> Allocate Budget</button>
          </form>

          <CompanyDataTable<CampaignBudgetAllocation>
            rows={allocations}
            getRowKey={(r, i) => r.allocationReference || r.id || i}
            emptyTitle="No budget allocations"
            emptyMessage="Allocate funding from the company referral wallet to activate this campaign budget."
            columns={[
              { key: 'ref', header: 'Reference', render: (r) => <span className="font-mono text-xs">{r.allocationReference || `#${r.id}`}</span> },
              { key: 'amount', header: 'Amount', render: (r) => `${r.currency} ${Number(r.amount).toLocaleString()}` },
              { key: 'type', header: 'Type', render: (r) => r.allocationType || 'ALLOCATION' },
              { key: 'notes', header: 'Notes', render: (r) => r.notes || '—' },
              { key: 'date', header: 'Created', render: (r) => r.createdAt || '—' },
            ]}
          />
        </>
      )}
    </div>
  );
};
