import React, { useState } from 'react';
import { X } from 'lucide-react';
import { CreateContractPayload } from '../../types/system-admin-enterprise.types';

export interface CreateContractModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: (payload: CreateContractPayload) => Promise<boolean>;
}

export const CreateContractModal: React.FC<CreateContractModalProps> = ({ isOpen, onClose, onSubmit }) => {
  const [organizationId, setOrganizationId] = useState('');
  const [contractName, setContractName] = useState('');
  const [currency, setCurrency] = useState('INR');
  const [annualContractValue, setAnnualContractValue] = useState('');
  const [billingCycle, setBillingCycle] = useState<CreateContractPayload['billingCycle']>('ANNUAL');
  const [effectiveFrom, setEffectiveFrom] = useState('');
  const [effectiveTo, setEffectiveTo] = useState('');
  const [notes, setNotes] = useState('');
  const [saving, setSaving] = useState(false);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!organizationId || !contractName.trim() || !annualContractValue) return;
    setSaving(true);
    const ok = await onSubmit({
      organizationId: Number(organizationId),
      contractName: contractName.trim(),
      currency,
      annualContractValue: Number(annualContractValue),
      billingCycle,
      effectiveFrom,
      effectiveTo,
      notes: notes.trim() || undefined,
    });
    setSaving(false);
    if (ok) {
      setOrganizationId('');
      setContractName('');
      setAnnualContractValue('');
      setNotes('');
      onClose();
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 backdrop-blur-xs p-4" role="dialog" aria-modal="true" aria-labelledby="create-contract-title">
      <div className="w-full max-w-lg rounded-2xl bg-white border border-slate-200 shadow-xl overflow-hidden">
        <div className="flex items-center justify-between px-5 py-4 border-b border-slate-100">
          <h2 id="create-contract-title" className="text-sm font-bold text-slate-900">Draft Enterprise Contract</h2>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>
        <form onSubmit={handleSubmit} className="p-5 space-y-3.5 text-xs">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Organization ID *</span>
              <input type="number" min={1} required value={organizationId} onChange={(e) => setOrganizationId(e.target.value)} placeholder="e.g. 101" className="w-full rounded-lg border border-slate-200 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Contract Name *</span>
              <input type="text" required value={contractName} onChange={(e) => setContractName(e.target.value)} placeholder="FY26 Enterprise MSA" className="w-full rounded-lg border border-slate-200 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Currency</span>
              <select value={currency} onChange={(e) => setCurrency(e.target.value)} className="w-full rounded-lg border border-slate-200 px-3 py-2 bg-white focus:outline-none focus:ring-2 focus:ring-blue-600">
                <option value="INR">INR</option>
                <option value="USD">USD</option>
                <option value="EUR">EUR</option>
              </select>
            </label>
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">ACV *</span>
              <input type="number" min={0} required value={annualContractValue} onChange={(e) => setAnnualContractValue(e.target.value)} placeholder="500000" className="w-full rounded-lg border border-slate-200 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Billing Cycle</span>
              <select value={billingCycle} onChange={(e) => setBillingCycle(e.target.value as CreateContractPayload['billingCycle'])} className="w-full rounded-lg border border-slate-200 px-3 py-2 bg-white focus:outline-none focus:ring-2 focus:ring-blue-600">
                <option value="ANNUAL">Annual</option>
                <option value="QUARTERLY">Quarterly</option>
                <option value="MONTHLY">Monthly</option>
              </select>
            </label>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Effective From *</span>
              <input type="date" required value={effectiveFrom} onChange={(e) => setEffectiveFrom(e.target.value)} className="w-full rounded-lg border border-slate-200 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Effective To *</span>
              <input type="date" required value={effectiveTo} onChange={(e) => setEffectiveTo(e.target.value)} className="w-full rounded-lg border border-slate-200 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
          </div>
          <label className="block space-y-1">
            <span className="font-semibold text-slate-700">Commercial Terms / Notes</span>
            <textarea rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} placeholder="Custom SLA, seat commit, and payment terms..." className="w-full rounded-lg border border-slate-200 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-600" />
          </label>
          <div className="flex justify-end gap-2 pt-2 border-t border-slate-100">
            <button type="button" onClick={onClose} className="px-3.5 py-2 rounded-lg border border-slate-200 text-slate-600 font-semibold hover:bg-slate-50 cursor-pointer">Cancel</button>
            <button type="submit" disabled={saving} className="px-4 py-2 rounded-lg bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-60 cursor-pointer">
              {saving ? 'Creating…' : 'Create Draft Contract'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
