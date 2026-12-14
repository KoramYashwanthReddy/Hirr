import React, { useState } from 'react';
import { X } from 'lucide-react';
import { CompanyOverrideItem } from '../../types/system-admin-billing.types';

export interface CreateOverrideModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: (payload: Partial<CompanyOverrideItem>) => Promise<boolean>;
}

export const CreateOverrideModal: React.FC<CreateOverrideModalProps> = ({ isOpen, onClose, onSubmit }) => {
  const [companyId, setCompanyId] = useState('');
  const [companyName, setCompanyName] = useState('');
  const [overrideType, setOverrideType] = useState<NonNullable<CompanyOverrideItem['overrideType']>>('CUSTOM_LIMIT');
  const [featureKey, setFeatureKey] = useState('MAX_ACTIVE_JOBS');
  const [overrideValue, setOverrideValue] = useState('');
  const [reason, setReason] = useState('');
  const [expiresAt, setExpiresAt] = useState('');
  const [saving, setSaving] = useState(false);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!companyId.trim() || !featureKey.trim() || !overrideValue.trim()) return;
    setSaving(true);
    const ok = await onSubmit({
      companyId: Number(companyId),
      companyName: companyName.trim() || `Company #${companyId}`,
      overrideType,
      featureKey: featureKey.trim(),
      overrideValue: overrideValue.trim(),
      reason: reason.trim() || 'Enterprise tenant override',
      expiresAt: expiresAt || undefined,
    });
    setSaving(false);
    if (ok) {
      setCompanyId('');
      setCompanyName('');
      setOverrideValue('');
      setReason('');
      setExpiresAt('');
      onClose();
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 backdrop-blur-xs p-4" role="dialog" aria-modal="true" aria-labelledby="create-override-title">
      <div className="w-full max-w-lg rounded-2xl bg-white border border-slate-200 shadow-xl overflow-hidden">
        <div className="flex items-center justify-between px-5 py-4 border-b border-slate-100">
          <h2 id="create-override-title" className="text-sm font-bold text-slate-900">Add Tenant Plan Override</h2>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>
        <form onSubmit={handleSubmit} className="p-5 space-y-4 text-xs">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Company ID *</span>
              <input type="number" min={1} required value={companyId} onChange={(e) => setCompanyId(e.target.value)} placeholder="e.g. 1042" className="w-full rounded-lg border border-slate-200 px-3 py-2 text-xs focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Company Name</span>
              <input type="text" value={companyName} onChange={(e) => setCompanyName(e.target.value)} placeholder="Optional label" className="w-full rounded-lg border border-slate-200 px-3 py-2 text-xs focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Override Type</span>
              <select value={overrideType} onChange={(e) => setOverrideType(e.target.value as NonNullable<CompanyOverrideItem['overrideType']>)} className="w-full rounded-lg border border-slate-200 px-3 py-2 text-xs bg-white focus:outline-none focus:ring-2 focus:ring-blue-600">
                <option value="CUSTOM_LIMIT">Custom Limit</option>
                <option value="GRANT">Grant Feature</option>
                <option value="REVOKE">Revoke Feature</option>
              </select>
            </label>
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Feature / Quota Key *</span>
              <input type="text" required value={featureKey} onChange={(e) => setFeatureKey(e.target.value)} placeholder="MAX_ACTIVE_JOBS" className="w-full rounded-lg border border-slate-200 px-3 py-2 text-xs font-mono focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Override Value *</span>
              <input type="text" required value={overrideValue} onChange={(e) => setOverrideValue(e.target.value)} placeholder="e.g. 250 or true" className="w-full rounded-lg border border-slate-200 px-3 py-2 text-xs font-mono focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Expires At</span>
              <input type="date" value={expiresAt} onChange={(e) => setExpiresAt(e.target.value)} className="w-full rounded-lg border border-slate-200 px-3 py-2 text-xs focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
          </div>
          <label className="block space-y-1">
            <span className="font-semibold text-slate-700">Justification / Ticket Reference</span>
            <input type="text" value={reason} onChange={(e) => setReason(e.target.value)} placeholder="e.g. Enterprise SLA amendment #ENT-402" className="w-full rounded-lg border border-slate-200 px-3 py-2 text-xs focus:outline-none focus:ring-2 focus:ring-blue-600" />
          </label>
          <div className="flex justify-end gap-2 pt-2 border-t border-slate-100">
            <button type="button" onClick={onClose} className="px-3.5 py-2 rounded-lg border border-slate-200 text-slate-600 font-semibold hover:bg-slate-50 cursor-pointer">Cancel</button>
            <button type="submit" disabled={saving} className="px-4 py-2 rounded-lg bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-60 cursor-pointer">
              {saving ? 'Applying…' : 'Apply Override'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
