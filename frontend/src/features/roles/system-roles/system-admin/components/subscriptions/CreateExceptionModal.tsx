import React, { useState } from 'react';
import { X } from 'lucide-react';
import { CreateExceptionPayload } from '../../types/system-admin-enterprise.types';

export interface CreateExceptionModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: (payload: CreateExceptionPayload) => Promise<boolean>;
}

export const CreateExceptionModal: React.FC<CreateExceptionModalProps> = ({ isOpen, onClose, onSubmit }) => {
  const [organizationId, setOrganizationId] = useState('');
  const [exceptionType, setExceptionType] = useState<CreateExceptionPayload['exceptionType']>('QUOTA_OVERRIDE');
  const [featureOrMetric, setFeatureOrMetric] = useState('MAX_ACTIVE_JOBS');
  const [overrideValue, setOverrideValue] = useState('');
  const [reason, setReason] = useState('');
  const [expiresAt, setExpiresAt] = useState('');
  const [saving, setSaving] = useState(false);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!organizationId || !featureOrMetric.trim() || !overrideValue.trim() || !reason.trim()) return;
    setSaving(true);
    const ok = await onSubmit({
      organizationId: Number(organizationId),
      exceptionType,
      featureOrMetric: featureOrMetric.trim(),
      overrideValue: overrideValue.trim(),
      reason: reason.trim(),
      expiresAt: expiresAt || undefined,
    });
    setSaving(false);
    if (ok) {
      setOrganizationId('');
      setOverrideValue('');
      setReason('');
      setExpiresAt('');
      onClose();
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 backdrop-blur-xs p-4" role="dialog" aria-modal="true" aria-labelledby="create-exception-title">
      <div className="w-full max-w-lg rounded-2xl bg-white border border-slate-200 shadow-xl overflow-hidden">
        <div className="flex items-center justify-between px-5 py-4 border-b border-slate-100">
          <h2 id="create-exception-title" className="text-sm font-bold text-slate-900">Request Subscription Exception</h2>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>
        <form onSubmit={handleSubmit} className="p-5 space-y-3.5 text-xs">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Organization ID *</span>
              <input type="number" min={1} required value={organizationId} onChange={(e) => setOrganizationId(e.target.value)} placeholder="e.g. 205" className="w-full rounded-lg border border-slate-200 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Exception Type</span>
              <select value={exceptionType} onChange={(e) => setExceptionType(e.target.value as CreateExceptionPayload['exceptionType'])} className="w-full rounded-lg border border-slate-200 px-3 py-2 bg-white focus:outline-none focus:ring-2 focus:ring-blue-600">
                <option value="QUOTA_OVERRIDE">Quota Override</option>
                <option value="GRACE_EXTENSION">Grace Extension</option>
                <option value="FEATURE_UNLOCK">Feature Unlock</option>
                <option value="PRICE_WAIVER">Price Waiver</option>
              </select>
            </label>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Feature / Metric *</span>
              <input type="text" required value={featureOrMetric} onChange={(e) => setFeatureOrMetric(e.target.value)} className="w-full rounded-lg border border-slate-200 px-3 py-2 font-mono focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Override Value *</span>
              <input type="text" required value={overrideValue} onChange={(e) => setOverrideValue(e.target.value)} placeholder="e.g. 500 or 14d" className="w-full rounded-lg border border-slate-200 px-3 py-2 font-mono focus:outline-none focus:ring-2 focus:ring-blue-600" />
            </label>
          </div>
          <label className="block space-y-1">
            <span className="font-semibold text-slate-700">Expires At</span>
            <input type="date" value={expiresAt} onChange={(e) => setExpiresAt(e.target.value)} className="w-full rounded-lg border border-slate-200 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-600" />
          </label>
          <label className="block space-y-1">
            <span className="font-semibold text-slate-700">SoD Business Justification *</span>
            <textarea rows={2} required value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Explain business justification for dual-control review..." className="w-full rounded-lg border border-slate-200 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-blue-600" />
          </label>
          <div className="flex justify-end gap-2 pt-2 border-t border-slate-100">
            <button type="button" onClick={onClose} className="px-3.5 py-2 rounded-lg border border-slate-200 text-slate-600 font-semibold hover:bg-slate-50 cursor-pointer">Cancel</button>
            <button type="submit" disabled={saving} className="px-4 py-2 rounded-lg bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-60 cursor-pointer">
              {saving ? 'Submitting…' : 'Submit Exception'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
