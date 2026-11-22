import React, { useState } from 'react';
import { X, Sliders, Check } from 'lucide-react';
import { TenantQuotaItem } from '../../types/system-admin-billing.types';

interface Props {
  quotaItem: TenantQuotaItem | null;
  onClose: () => void;
  onConfirm: (companyId: number, adjustment: { resource: string; newLimit: number; reason: string }) => Promise<void>;
}

export const AdjustQuotaModal: React.FC<Props> = ({ quotaItem, onClose, onConfirm }) => {
  if (!quotaItem) return null;

  const [resource, setResource] = useState('jobs');
  const [newLimit, setNewLimit] = useState(quotaItem.activeJobsLimit);
  const [reason, setReason] = useState('Enterprise customer renewal override');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await onConfirm(quotaItem.companyId, { resource, newLimit, reason });
      onClose();
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl border border-slate-200 shadow-xl w-full max-w-md overflow-hidden animate-in fade-in zoom-in-95">
        <div className="p-4 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Sliders className="w-5 h-5 text-blue-600" />
            <h2 className="text-sm font-bold text-slate-900">Adjust Tenant Quota Limit</h2>
          </div>
          <button type="button" onClick={onClose} className="p-1 rounded-lg text-slate-400 hover:text-slate-700 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-5 space-y-4">
          <div className="p-3 rounded-xl bg-slate-50 text-xs text-slate-600">
            <span className="font-bold text-slate-800">{quotaItem.companyName}</span>
            <p className="text-[11px] text-slate-500 mt-0.5">Currently subscribed to {quotaItem.planName}</p>
          </div>

          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">Target Resource</label>
            <select
              value={resource}
              onChange={(e) => {
                setResource(e.target.value);
                if (e.target.value === 'jobs') setNewLimit(quotaItem.activeJobsLimit);
                if (e.target.value === 'seats') setNewLimit(quotaItem.recruiterSeatsLimit);
                if (e.target.value === 'views') setNewLimit(quotaItem.resumeViewsLimit);
              }}
              className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 bg-white"
            >
              <option value="jobs">Active Job Openings</option>
              <option value="seats">Recruiter Team Seats</option>
              <option value="views">Candidate Resume Views</option>
            </select>
          </div>

          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">New Limit Capacity</label>
            <input
              type="number"
              min="1"
              required
              value={newLimit}
              onChange={(e) => setNewLimit(Number(e.target.value))}
              className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 font-bold"
            />
          </div>

          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">Mandatory Audit Justification</label>
            <textarea
              rows={2}
              required
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 resize-none"
            />
          </div>

          <div className="pt-2 flex items-center justify-end gap-2 border-t border-slate-100">
            <button type="button" onClick={onClose} className="px-3.5 py-2 rounded-xl text-xs font-semibold text-slate-500 hover:bg-slate-100">
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="px-4 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 flex items-center gap-1.5 disabled:opacity-50"
            >
              <Check className="w-3.5 h-3.5" />
              {submitting ? 'Applying...' : 'Apply Quota Adjustment'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
