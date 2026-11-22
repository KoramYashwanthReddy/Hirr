import React, { useState } from 'react';
import { CheckCircle2, XCircle, HelpCircle, Send, AlertTriangle } from 'lucide-react';
import { CompanyVerificationItem } from '../../../types/system-admin.types';

export interface VerificationDecisionTabProps {
  verification: CompanyVerificationItem;
  isSubmitting: boolean;
  onSubmitDecision: (
    action: string,
    reason?: string,
    internalNotes?: string,
    requestedItems?: string[]
  ) => Promise<boolean>;
}

export const VerificationDecisionTab: React.FC<VerificationDecisionTabProps> = ({
  verification,
  isSubmitting,
  onSubmitDecision,
}) => {
  const [action, setAction] = useState<'APPROVE' | 'REQUEST_INFO' | 'REJECT'>('APPROVE');
  const [reason, setReason] = useState<string>('');
  const [internalNotes, setInternalNotes] = useState<string>('');
  const [requestedItemsInput, setRequestedItemsInput] = useState<string>('');
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    const requestedItems = requestedItemsInput
      ? requestedItemsInput.split(',').map((s) => s.trim()).filter(Boolean)
      : [];

    const ok = await onSubmitDecision(action, reason, internalNotes, requestedItems);
    if (ok) {
      setFeedback({ type: 'success', message: `Verification decision [${action}] recorded successfully!` });
      setReason('');
      setInternalNotes('');
      setRequestedItemsInput('');
    } else {
      setFeedback({ type: 'error', message: 'Failed to record verification decision. Please retry.' });
    }
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-5 text-xs">
      <div>
        <h4 className="font-display font-bold text-sm text-slate-900 mb-1">
          Compliance Reviewer Decision Console
        </h4>
        <p className="text-slate-500 text-[11px]">
          Execute an authoritative KYB adjudication for <strong>{verification.companyName}</strong>. All actions are logged to the immutable audit trail.
        </p>
      </div>

      {feedback && (
        <div className={`p-3 rounded-xl border text-xs font-semibold ${
          feedback.type === 'success'
            ? 'bg-emerald-50 text-emerald-800 border-emerald-200'
            : 'bg-rose-50 text-rose-800 border-rose-200'
        }`}>
          {feedback.message}
        </div>
      )}

      {/* Action Selector Radio Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
        <label className={`p-3.5 rounded-xl border-2 cursor-pointer flex items-center gap-3 transition-all ${
          action === 'APPROVE'
            ? 'border-emerald-600 bg-emerald-50/50 shadow-xs'
            : 'border-slate-200 bg-white hover:border-slate-300'
        }`}>
          <input
            type="radio"
            name="decisionAction"
            value="APPROVE"
            checked={action === 'APPROVE'}
            onChange={() => setAction('APPROVE')}
            className="sr-only"
          />
          <CheckCircle2 className={`w-5 h-5 shrink-0 ${action === 'APPROVE' ? 'text-emerald-600' : 'text-slate-400'}`} />
          <div>
            <div className="font-bold text-slate-900">Approve KYB</div>
            <div className="text-[10px] text-slate-500">Enable public job postings</div>
          </div>
        </label>

        <label className={`p-3.5 rounded-xl border-2 cursor-pointer flex items-center gap-3 transition-all ${
          action === 'REQUEST_INFO'
            ? 'border-amber-600 bg-amber-50/50 shadow-xs'
            : 'border-slate-200 bg-white hover:border-slate-300'
        }`}>
          <input
            type="radio"
            name="decisionAction"
            value="REQUEST_INFO"
            checked={action === 'REQUEST_INFO'}
            onChange={() => setAction('REQUEST_INFO')}
            className="sr-only"
          />
          <HelpCircle className={`w-5 h-5 shrink-0 ${action === 'REQUEST_INFO' ? 'text-amber-600' : 'text-slate-400'}`} />
          <div>
            <div className="font-bold text-slate-900">Request Info</div>
            <div className="text-[10px] text-slate-500">Require additional docs</div>
          </div>
        </label>

        <label className={`p-3.5 rounded-xl border-2 cursor-pointer flex items-center gap-3 transition-all ${
          action === 'REJECT'
            ? 'border-rose-600 bg-rose-50/50 shadow-xs'
            : 'border-slate-200 bg-white hover:border-slate-300'
        }`}>
          <input
            type="radio"
            name="decisionAction"
            value="REJECT"
            checked={action === 'REJECT'}
            onChange={() => setAction('REJECT')}
            className="sr-only"
          />
          <XCircle className={`w-5 h-5 shrink-0 ${action === 'REJECT' ? 'text-rose-600' : 'text-slate-400'}`} />
          <div>
            <div className="font-bold text-slate-900">Reject Application</div>
            <div className="text-[10px] text-slate-500">Block platform publishing</div>
          </div>
        </label>
      </div>

      {/* Decision Reason / Public Explanation */}
      <div className="space-y-1.5">
        <label className="font-bold text-slate-700">
          Reason / Applicant Notice {action !== 'APPROVE' && <span className="text-rose-500">*</span>}
        </label>
        <textarea
          rows={3}
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          placeholder={
            action === 'APPROVE'
              ? 'Verification verified through automated DNS/KYB validation (Optional).'
              : action === 'REQUEST_INFO'
              ? 'Please submit official certificate of incorporation and executive verification ID.'
              : 'Application rejected due to fraudulent domain representation.'
          }
          className="w-full p-3 rounded-xl border border-slate-200 bg-slate-50/50 focus:bg-white text-xs font-medium text-slate-800 placeholder-slate-400 focus:outline-hidden focus:border-blue-600 transition-all"
        />
      </div>

      {/* Requested Items (for REQUEST_INFO) */}
      {action === 'REQUEST_INFO' && (
        <div className="space-y-1.5">
          <label className="font-bold text-slate-700">
            Requested Documentation Items (Comma separated)
          </label>
          <input
            type="text"
            value={requestedItemsInput}
            onChange={(e) => setRequestedItemsInput(e.target.value)}
            placeholder="e.g. Tax Registration Certificate, Utility Bill, Government ID"
            className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50/50 focus:bg-white text-xs font-medium text-slate-800 focus:outline-hidden focus:border-blue-600 transition-all"
          />
        </div>
      )}

      {/* Internal Compliance Notes */}
      <div className="space-y-1.5">
        <label className="font-bold text-slate-700">Internal Audit Notes (Confidential)</label>
        <input
          type="text"
          value={internalNotes}
          onChange={(e) => setInternalNotes(e.target.value)}
          placeholder="e.g. Verified with state corporate registry. No previous risk incidents."
          className="w-full p-2.5 rounded-xl border border-slate-200 bg-slate-50/50 focus:bg-white text-xs font-medium text-slate-800 focus:outline-hidden focus:border-blue-600 transition-all"
        />
      </div>

      {/* Submit Button */}
      <div className="pt-2 flex items-center justify-end">
        <button
          type="submit"
          disabled={isSubmitting || (action !== 'APPROVE' && !reason.trim())}
          className="px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs transition-colors cursor-pointer flex items-center gap-2 shadow-xs shadow-blue-600/20 disabled:opacity-50"
        >
          <Send className="w-3.5 h-3.5" />
          <span>{isSubmitting ? 'Recording Decision...' : `Submit [${action}] Decision`}</span>
        </button>
      </div>
    </form>
  );
};
