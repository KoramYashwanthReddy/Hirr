import React, { useEffect, useState } from 'react';
import { Plus, RefreshCw, XCircle } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyContractsExceptionsApi } from '../../api/company-contracts-exceptions.api';
import {
  EffectiveSubscriptionAccess,
  SubscriptionException,
} from '../../types/company-referral-governance.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../index';
import { CompanyModalDialog } from '../modals/CompanyModalDialog';

const EXCEPTION_TYPES = [
  'ACCESS_EXTENSION',
  'GRACE_PERIOD_EXTENSION',
  'SUSPENSION_EXEMPTION',
  'QUOTA_INCREASE',
  'USAGE_LIMIT_ADJUSTMENT',
  'SEAT_LIMIT_EXCEPTION',
  'FEATURE_GRANT',
  'COMMERCIAL_ADJUSTMENT',
] as const;

export const SubscriptionExceptionsPanel: React.FC = () => {
  const [access, setAccess] = useState<EffectiveSubscriptionAccess | null>(null);
  const [items, setItems] = useState<SubscriptionException[]>([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [exceptionType, setExceptionType] = useState<string>('QUOTA_INCREASE');
  const [riskLevel, setRiskLevel] = useState('MEDIUM');
  const [title, setTitle] = useState('');
  const [justification, setJustification] = useState('');
  const [requestedSeats, setRequestedSeats] = useState('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [eff, list] = await Promise.all([
        companyContractsExceptionsApi.getEffectiveAccess(),
        companyContractsExceptionsApi.listExceptions(statusFilter || undefined),
      ]);
      setAccess(eff);
      setItems(list);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, [statusFilter]);

  const handleRequest = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setNotice(null);
    try {
      const created = await companyContractsExceptionsApi.requestException({
        exceptionType,
        riskLevel,
        title: title.trim(),
        justification: justification.trim(),
        requestedSeatLimit: requestedSeats ? Number(requestedSeats) : undefined,
        effectiveFrom: new Date().toISOString().slice(0, 19),
      });
      setTitle('');
      setJustification('');
      setRequestedSeats('');
      setShowForm(false);
      setNotice(`Exception request ${created.exceptionNumber} submitted.`);
      await load();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  const handleCancel = async (id: number) => {
    setBusy(true);
    try {
      await companyContractsExceptionsApi.cancelException(id);
      setNotice(`Exception #${id} cancelled.`);
      await load();
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  if (loading && !access) return <CompanyStateBanner variant="loading" title="Loading Subscription Exceptions" />;

  return (
    <div className="space-y-6">
      {notice && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">{notice}</div>}
      {error && <CompanyStateBanner variant={error.status === 403 ? 'forbidden' : 'error'} title="Subscription exception error" message={error.message} correlationId={error.correlationId} onRetry={load} />}

      <div className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-4`}>
        <div>
          <h2 className="font-display text-base font-semibold">Subscription Exceptions & Effective Access</h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{access?.explanation || 'Request temporary quota, seat, or grace-period overrides.'}</p>
        </div>
        <div className="flex items-center gap-2">
          <button type="button" onClick={() => setShowForm((s) => !s)} className={companyRoleStyles.primaryBtn}><Plus className="w-4 h-4" /> Request Exception</button>
          <button type="button" onClick={load} disabled={loading} className={companyRoleStyles.secondaryBtn}><RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} /> Refresh</button>
        </div>
      </div>

      {access && (
        <CompanyStatGrid
          items={[
            { label: 'Effective Status', value: access.effectiveStatus || access.standardStatus || '—', tone: access.accessGranted ? 'green' : 'red' },
            { label: 'Effective Seat Limit', value: access.effectiveSeatLimit ?? access.standardSeatLimit ?? '—', tone: 'blue' },
            { label: 'Active Exceptions', value: access.activeExceptionCount },
            { label: 'Suspension Exempt', value: access.suspensionExempt ? 'YES' : 'NO' },
          ]}
        />
      )}

      <CompanyModalDialog open={showForm} title="Request Subscription Exception" subtitle="Submit a temporary quota, seat, or grace-period override request." onClose={() => setShowForm(false)}>
        <form onSubmit={handleRequest} className="space-y-3 text-xs">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label htmlFor="exc-type" className="block font-medium mb-1">Exception Type</label>
              <select id="exc-type" value={exceptionType} onChange={(e) => setExceptionType(e.target.value)} className={companyRoleStyles.input}>
                {EXCEPTION_TYPES.map((t) => <option key={t} value={t}>{t.replace(/_/g, ' ')}</option>)}
              </select>
            </div>
            <div>
              <label htmlFor="exc-risk" className="block font-medium mb-1">Risk Level</label>
              <select id="exc-risk" value={riskLevel} onChange={(e) => setRiskLevel(e.target.value)} className={companyRoleStyles.input}>
                <option value="LOW">LOW</option>
                <option value="MEDIUM">MEDIUM</option>
                <option value="HIGH">HIGH</option>
              </select>
            </div>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label htmlFor="exc-title" className="block font-medium mb-1">Title *</label>
              <input id="exc-title" required value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Q4 Hiring Surge Seat Extension" className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="exc-seats" className="block font-medium mb-1">Requested Seat Limit</label>
              <input id="exc-seats" type="number" min={1} value={requestedSeats} onChange={(e) => setRequestedSeats(e.target.value)} className={companyRoleStyles.input} />
            </div>
          </div>
          <div>
            <label htmlFor="exc-just" className="block font-medium mb-1">Business Justification *</label>
            <textarea id="exc-just" rows={2} required value={justification} onChange={(e) => setJustification(e.target.value)} placeholder="Explain why this temporary exception is required" className={companyRoleStyles.input} />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setShowForm(false)} className={companyRoleStyles.secondaryBtn}>Cancel</button>
            <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}>Submit Request</button>
          </div>
        </form>
      </CompanyModalDialog>

      <div className="flex items-center justify-between gap-3">
        <h3 className="font-display text-sm font-semibold">Exception Requests</h3>
        <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} className={`${companyRoleStyles.input} w-48`}>
          <option value="">All Statuses</option>
          <option value="DRAFT">Draft</option>
          <option value="PENDING_APPROVAL">Pending Approval</option>
          <option value="ACTIVE">Active</option>
          <option value="REJECTED">Rejected</option>
          <option value="CANCELLED">Cancelled</option>
        </select>
      </div>

      <CompanyDataTable<SubscriptionException>
        rows={items}
        getRowKey={(r) => r.exceptionNumber || r.id}
        emptyTitle="No subscription exceptions"
        emptyMessage="Submit an exception request if your organization needs temporary capacity or lifecycle adjustments."
        columns={[
          { key: 'num', header: 'Number', render: (r) => <span className="font-mono text-xs">{r.exceptionNumber}</span> },
          { key: 'title', header: 'Title', render: (r) => <span className="font-medium">{r.title}</span> },
          { key: 'type', header: 'Type', render: (r) => r.exceptionType.replace(/_/g, ' ') },
          { key: 'risk', header: 'Risk', render: (r) => r.riskLevel },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status}</span> },
          {
            key: 'actions',
            header: 'Actions',
            render: (r) =>
              (r.status === 'DRAFT' || r.status === 'PENDING_APPROVAL') ? (
                <button type="button" disabled={busy} onClick={() => handleCancel(r.id)} className="text-xs text-red-600 hover:underline inline-flex items-center gap-1">
                  <XCircle className="w-3.5 h-3.5" /> Cancel
                </button>
              ) : <span className="text-xs text-[#71717A]">—</span>,
          },
        ]}
      />
    </div>
  );
};
