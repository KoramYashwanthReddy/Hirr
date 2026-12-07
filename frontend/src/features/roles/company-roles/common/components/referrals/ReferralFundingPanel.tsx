import React, { useEffect, useState } from 'react';
import { CheckCircle2, Plus, RefreshCw, XCircle } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyReferralFundingApi } from '../../api/company-referral-funding.api';
import { FundingAccount, FundingTransaction } from '../../types/company-referral-finance.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../index';

const FUNDING_METHODS = ['GATEWAY_CHECKOUT', 'MANUAL_WIRE', 'ACH_TRANSFER', 'CORPORATE_CREDIT'] as const;

export const ReferralFundingPanel: React.FC = () => {
  const [account, setAccount] = useState<FundingAccount | null>(null);
  const [transactions, setTransactions] = useState<FundingTransaction[]>([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [showTopUp, setShowTopUp] = useState(false);
  const [amount, setAmount] = useState('500');
  const [fundingMethod, setFundingMethod] = useState<string>('GATEWAY_CHECKOUT');
  const [notes, setNotes] = useState('');
  const [busy, setBusy] = useState(false);
  const [banner, setBanner] = useState<string | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [acc, txs] = await Promise.all([
        companyReferralFundingApi.getFundingAccount(),
        companyReferralFundingApi.getTransactions(statusFilter || undefined),
      ]);
      setAccount(acc);
      setTransactions(txs);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, [statusFilter]);

  const handleTopUp = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setBanner(null);
    try {
      const tx = await companyReferralFundingApi.initiateFunding({
        amount: Number(amount),
        currency: account?.currency,
        fundingMethod,
        notes: notes.trim() || undefined,
      });
      setShowTopUp(false);
      setNotes('');
      setBanner(`Funding transaction ${tx.transactionReference} initiated (${tx.status}).`);
      await load();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleConfirm = async (txRef: string) => {
    setBusy(true);
    try {
      await companyReferralFundingApi.confirmFunding(txRef, `PAY-${Date.now()}`, 'Confirmed via Company Portal');
      setBanner(`Transaction ${txRef} confirmed and credited.`);
      await load();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleCancel = async (txRef: string) => {
    setBusy(true);
    try {
      await companyReferralFundingApi.cancelFunding(txRef, 'Cancelled from Company Portal');
      setBanner(`Transaction ${txRef} cancelled.`);
      await load();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  if (loading && !account) return <CompanyStateBanner variant="loading" title="Loading Referral Funding Account" />;
  if (error && !account) {
    return (
      <CompanyStateBanner
        variant={error.status === 403 ? 'forbidden' : 'error'}
        title="Unable to load referral funding"
        message={error.message}
        correlationId={error.correlationId}
        onRetry={load}
      />
    );
  }

  const cur = account?.currency || '';
  const fmt = (v?: number) => `${cur ? `${cur} ` : ''}${Number(v ?? 0).toLocaleString()}`;

  return (
    <div className="space-y-6">
      {banner && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">{banner}</div>}
      {error && <CompanyStateBanner variant="error" title="Funding action failed" message={error.message} correlationId={error.correlationId} />}

      <div className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-4`}>
        <div>
          <h2 className="font-display text-base font-semibold">Referral Funding Account {account?.accountNumber ? `(${account.accountNumber})` : ''}</h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">Status: <span className="font-medium">{account?.status || '—'}</span></p>
        </div>
        <div className="flex items-center gap-2">
          <button type="button" onClick={() => setShowTopUp((s) => !s)} className={companyRoleStyles.primaryBtn}>
            <Plus className="w-4 h-4" /> Initiate Top-Up
          </button>
          <button type="button" onClick={load} disabled={loading} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
        </div>
      </div>

      <CompanyStatGrid
        items={[
          { label: 'Available Balance', value: fmt(account?.availableBalance), tone: 'blue' },
          { label: 'Reserved in Campaigns', value: fmt(account?.reservedBalance) },
          { label: 'Lifetime Funded', value: fmt(account?.lifetimeFunded), tone: 'green' },
          { label: 'Lifetime Disbursed', value: fmt(account?.lifetimeDisbursed) },
        ]}
      />

      {showTopUp && (
        <form onSubmit={handleTopUp} className={`${companyRoleStyles.card} grid grid-cols-1 sm:grid-cols-4 gap-4 items-end`}>
          <div>
            <label className="block text-xs font-medium mb-1">Amount ({cur || 'Currency'}) *</label>
            <input type="number" min={1} step="0.01" required value={amount} onChange={(e) => setAmount(e.target.value)} className={companyRoleStyles.input} />
          </div>
          <div>
            <label className="block text-xs font-medium mb-1">Funding Method</label>
            <select value={fundingMethod} onChange={(e) => setFundingMethod(e.target.value)} className={companyRoleStyles.input}>
              {FUNDING_METHODS.map((m) => <option key={m} value={m}>{m.replace(/_/g, ' ')}</option>)}
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium mb-1">Notes</label>
            <input value={notes} onChange={(e) => setNotes(e.target.value)} placeholder="Optional reference" className={companyRoleStyles.input} />
          </div>
          <div className="flex gap-2">
            <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}>{busy ? 'Submitting...' : 'Submit Top-Up'}</button>
            <button type="button" onClick={() => setShowTopUp(false)} className={companyRoleStyles.secondaryBtn}>Cancel</button>
          </div>
        </form>
      )}

      <div className="flex items-center justify-between gap-3">
        <h3 className="font-display text-sm font-semibold">Funding Transactions</h3>
        <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} className={`${companyRoleStyles.input} w-48`}>
          <option value="">All Statuses</option>
          <option value="INITIATED">Initiated</option>
          <option value="PENDING">Pending</option>
          <option value="COMPLETED">Completed</option>
          <option value="FAILED">Failed</option>
          <option value="CANCELLED">Cancelled</option>
        </select>
      </div>

      <CompanyDataTable<FundingTransaction>
        rows={transactions}
        getRowKey={(r) => r.transactionReference || r.id}
        emptyTitle="No funding transactions"
        emptyMessage="Initiate a funding top-up to add balance for referral campaigns."
        columns={[
          { key: 'ref', header: 'Reference', render: (r) => <span className="font-mono text-xs">{r.transactionReference}</span> },
          { key: 'type', header: 'Type', render: (r) => r.transactionType },
          { key: 'amount', header: 'Amount', render: (r) => `${r.currency} ${Number(r.amount).toLocaleString()}` },
          { key: 'method', header: 'Method', render: (r) => r.fundingMethod?.replace(/_/g, ' ') || '—' },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status}</span> },
          {
            key: 'actions',
            header: 'Actions',
            render: (r) =>
              (r.status === 'INITIATED' || r.status === 'PENDING') ? (
                <div className="flex items-center gap-2">
                  <button type="button" disabled={busy} onClick={() => handleConfirm(r.transactionReference)} className="text-xs text-emerald-600 hover:underline inline-flex items-center gap-1">
                    <CheckCircle2 className="w-3.5 h-3.5" /> Confirm
                  </button>
                  <button type="button" disabled={busy} onClick={() => handleCancel(r.transactionReference)} className="text-xs text-red-600 hover:underline inline-flex items-center gap-1">
                    <XCircle className="w-3.5 h-3.5" /> Cancel
                  </button>
                </div>
              ) : <span className="text-xs text-[#71717A]">—</span>,
          },
        ]}
      />
    </div>
  );
};
