import React, { useEffect, useState } from 'react';
import { Calculator, FileText, RefreshCw } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyContractsExceptionsApi } from '../../api/company-contracts-exceptions.api';
import {
  ContractDocument,
  ContractPricingBreakdown,
  ContractVersion,
  EnterpriseContract,
} from '../../types/company-referral-governance.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../index';

export const EnterpriseContractsPanel: React.FC = () => {
  const [contract, setContract] = useState<EnterpriseContract | null>(null);
  const [pricing, setPricing] = useState<ContractPricingBreakdown | null>(null);
  const [versions, setVersions] = useState<ContractVersion[]>([]);
  const [documents, setDocuments] = useState<ContractDocument[]>([]);
  const [seatSim, setSeatSim] = useState('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<CompanyApiError | null>(null);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [c, p] = await Promise.all([
        companyContractsExceptionsApi.getOrganizationContract(),
        companyContractsExceptionsApi.getSubscriptionPricing(),
      ]);
      setContract(c);
      setPricing(p);
      if (c?.id) {
        setSeatSim(c.committedSeats ? String(c.committedSeats) : '');
        const [vers, docs] = await Promise.all([
          companyContractsExceptionsApi.getContractVersions(c.id),
          companyContractsExceptionsApi.getContractDocuments(c.id),
        ]);
        setVersions(vers);
        setDocuments(docs);
      }
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, []);

  const handleSimulate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!contract?.id) return;
    setBusy(true);
    try {
      setPricing(await companyContractsExceptionsApi.previewContractPricing(contract.id, seatSim ? Number(seatSim) : undefined));
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setBusy(false);
    }
  };

  if (loading) return <CompanyStateBanner variant="loading" title="Loading Enterprise Contract & Pricing" />;
  if (error) {
    return (
      <CompanyStateBanner
        variant={error.status === 403 ? 'forbidden' : 'error'}
        title="Unable to load enterprise contract"
        message={error.message}
        correlationId={error.correlationId}
        onRetry={load}
      />
    );
  }

  if (!contract) {
    return (
      <CompanyStateBanner
        variant="empty"
        title="No Active Enterprise Contract"
        message="Your organization is currently on standard self-serve subscription pricing."
        onRetry={load}
      />
    );
  }

  const cur = pricing?.currency || contract.currency || '';
  const fmt = (v?: number) => (v != null ? `${cur ? `${cur} ` : ''}${Number(v).toLocaleString()}` : '—');

  return (
    <div className="space-y-6">
      <div className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-4`}>
        <div>
          <h2 className="font-display text-base font-semibold">{contract.title || `Contract ${contract.contractNumber}`}</h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">
            Number: <span className="font-mono">{contract.contractNumber}</span> · Owner: {contract.contractOwnerEmail || '—'}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <span className={companyRoleStyles.badge}>{contract.status}</span>
          <button type="button" onClick={load} className={companyRoleStyles.secondaryBtn}><RefreshCw className="w-4 h-4" /> Refresh</button>
        </div>
      </div>

      <CompanyStatGrid
        items={[
          { label: 'Committed Seats', value: contract.committedSeats ?? '—', tone: 'blue' },
          { label: 'Billing Interval', value: contract.billingInterval || '—' },
          { label: 'Minimum Commitment', value: fmt(contract.minimumFinancialCommitment) },
          { label: 'Current Version', value: `v${contract.currentVersionNumber ?? 1}`, tone: 'green' },
        ]}
      />

      {pricing && (
        <form onSubmit={handleSimulate} className={`${companyRoleStyles.card} space-y-4`}>
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <h3 className="font-display text-sm font-semibold">Contract Pricing Simulator</h3>
              <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{pricing.pricingExplanation || 'Live breakdown using active contract terms.'}</p>
            </div>
            <div className="flex items-end gap-2">
              <div>
                <label className="block text-xs font-medium mb-1">Simulate Seats</label>
                <input type="number" min={1} value={seatSim} onChange={(e) => setSeatSim(e.target.value)} className={`${companyRoleStyles.input} w-32`} />
              </div>
              <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}><Calculator className="w-4 h-4" /> Preview</button>
            </div>
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs pt-2 border-t border-[#E4E4E7] dark:border-[#27272A]">
            <div><span className="text-[#71717A] block">Negotiated Base</span><span className="font-medium">{fmt(pricing.negotiatedBasePrice)}</span></div>
            <div><span className="text-[#71717A] block">Discount</span><span className="font-medium">{fmt(pricing.discountAmount)}</span></div>
            <div><span className="text-[#71717A] block">Tax</span><span className="font-medium">{fmt(pricing.taxAmount)}</span></div>
            <div><span className="text-[#71717A] block">Final Payable</span><span className="font-semibold text-[#2563EB]">{fmt(pricing.finalPayableAmount)}</span></div>
          </div>
        </form>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="space-y-3">
          <h3 className="font-display text-sm font-semibold">Contract Versions</h3>
          <CompanyDataTable<ContractVersion>
            rows={versions}
            getRowKey={(r) => r.id}
            emptyTitle="No versions recorded"
            emptyMessage="Approved contract amendments will appear here."
            columns={[
              { key: 'ver', header: 'Version', render: (r) => `v${r.versionNumber}` },
              { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status || 'ACTIVE'}</span> },
              { key: 'date', header: 'Effective', render: (r) => r.effectiveFrom || r.createdAt || '—' },
            ]}
          />
        </div>
        <div className="space-y-3">
          <h3 className="font-display text-sm font-semibold">Contract Documents</h3>
          <CompanyDataTable<ContractDocument>
            rows={documents}
            getRowKey={(r) => r.id}
            emptyTitle="No documents attached"
            emptyMessage="Executed MSAs and order forms will appear here."
            columns={[
              { key: 'name', header: 'Document', render: (r) => <span className="inline-flex items-center gap-1.5 font-medium"><FileText className="w-3.5 h-3.5" /> {r.documentName || `Document #${r.id}`}</span> },
              { key: 'type', header: 'Type', render: (r) => r.documentType || 'PDF' },
              { key: 'date', header: 'Uploaded', render: (r) => r.uploadedAt || '—' },
            ]}
          />
        </div>
      </div>
    </div>
  );
};
