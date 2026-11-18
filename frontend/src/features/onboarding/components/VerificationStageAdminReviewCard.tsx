import React, { useState } from 'react';
import {
  ShieldCheck, AlertTriangle, Clock, CheckCircle2, History,
  MessageSquare, FileEdit, ExternalLink, Loader2,
} from 'lucide-react';
import { StageDataModel } from '../data/verificationStages.data';

interface AdminReviewCardProps {
  stage: StageDataModel;
  onOpenFormModal?: () => void;
}

export const VerificationStageAdminReviewCard: React.FC<AdminReviewCardProps> = ({
  stage,
  onOpenFormModal,
}) => {
  const [showHistory, setShowHistory] = useState(false);
  const [isOpening, setIsOpening] = useState(false);

  const handleOpenForm = () => {
    if (isOpening || !onOpenFormModal) return;
    setIsOpening(true);
    onOpenFormModal();
    setTimeout(() => setIsOpening(false), 400);
  };

  const isAction = stage.status === 'ACTION_REQUIRED';
  const isDone = stage.status === 'COMPLETED';
  const isUnderReview = stage.status === 'UNDER_REVIEW';

  return (
    <div
      className={`rounded-2xl border p-5 sm:p-6 shadow-xs space-y-5 bg-white ${
        isAction ? 'border-amber-300 ring-1 ring-amber-300/30' : 'border-zinc-200'
      }`}
    >
      {/* Header with status badge */}
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-zinc-100 pb-3">
        <div>
          <span className="text-[10px] font-mono font-bold text-zinc-400 uppercase tracking-wider">
            Platform Adjudication
          </span>
          <h3 className="text-sm font-bold text-zinc-900 font-display flex items-center gap-2">
            <ShieldCheck size={16} className={isDone ? 'text-emerald-600' : isAction ? 'text-amber-500' : 'text-blue-600'} />
            <span>Admin Review &amp; Statutory Decisions</span>
          </h3>
        </div>

        <span
          className={`text-[10px] font-bold px-3 py-1 rounded-full uppercase tracking-wider border ${
            isDone
              ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
              : isAction
              ? 'bg-amber-50 text-amber-700 border-amber-300'
              : isUnderReview
              ? 'bg-blue-50 text-blue-700 border-blue-200'
              : 'bg-zinc-100 text-zinc-600 border-zinc-200'
          }`}
        >
          {stage.statusLabel}
        </span>
      </div>

      {/* Reviewer Meta & Notes Box */}
      <div className="space-y-3 text-xs">
        <div className="flex flex-wrap items-center justify-between gap-2 pb-2.5 border-b border-zinc-100">
          <div>
            <span className="font-bold text-zinc-900 block">{stage.reviewerName}</span>
            <span className="text-[11px] text-zinc-500">{stage.reviewerRole}</span>
          </div>
          <span className="text-[11px] font-mono text-zinc-400 flex items-center gap-1">
            <Clock size={12} />
            <span>{stage.reviewedAt}</span>
          </span>
        </div>

        <div className="space-y-1">
          <span className="text-[10px] font-bold text-zinc-500 uppercase tracking-wider block">
            Official Compliance Remarks
          </span>
          <p className="text-xs text-zinc-800 leading-relaxed font-normal">
            {stage.reviewNotes}
          </p>
        </div>
      </div>

      {/* Modifications Requested Items */}
      {stage.modificationsRequested && stage.modificationsRequested.length > 0 && (
        <div className="p-4 rounded-xl bg-amber-50/70 border border-amber-200 space-y-3">
          <div className="flex items-center gap-2 text-amber-900 text-xs font-bold">
            <AlertTriangle size={15} className="text-amber-600 shrink-0" />
            <span>Specific Modifications Requested by Admin:</span>
          </div>
          <div className="divide-y divide-amber-200/60">
            {stage.modificationsRequested.map((mod, idx) => (
              <div key={idx} className="py-2.5 first:pt-0 last:pb-0 text-xs space-y-1">
                <div className="flex items-center justify-between">
                  <span className="font-bold text-zinc-900">{mod.fieldName}</span>
                  <span className="text-[10px] font-bold text-amber-700 bg-amber-100 px-2 py-0.5 rounded-full border border-amber-200">
                    Action Required
                  </span>
                </div>
                <p className="text-[11px] text-amber-950 font-medium">{mod.requestedChange}</p>
                <div className="text-[10px] text-zinc-500 font-mono">Current: {mod.currentValue}</div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Display previous company response if present */}
      {stage.companyResponse && (
        <div className="p-4 rounded-xl bg-blue-50/50 border border-blue-200 text-xs space-y-1.5">
          <div className="flex items-center justify-between text-blue-900 font-bold">
            <span className="flex items-center gap-1.5">
              <MessageSquare size={13} className="text-blue-600" />
              <span>Your Submitted Clarification / Modifications:</span>
            </span>
            {stage.companyResponseAt && <span className="text-[10px] font-mono text-blue-600">{stage.companyResponseAt}</span>}
          </div>
          <p className="text-xs text-blue-950 leading-relaxed font-normal">
            {stage.companyResponse}
          </p>
        </div>
      )}

      {/* Action Required Callout Banner */}
      {isAction && onOpenFormModal && (
        <div className="pt-2 border-t border-zinc-100 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 bg-amber-50/60 p-4 rounded-xl border border-amber-200">
          <div>
            <span className="text-xs font-bold text-amber-950 block">
              Action Required: Submit Corrections
            </span>
            <span className="text-[11px] text-amber-800">
              Submit revised documents or updated details requested by HirrApp compliance.
            </span>
          </div>

          <button
            type="button"
            disabled={isOpening}
            onClick={handleOpenForm}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-bold transition-all duration-150 active:scale-95 cursor-pointer shadow-xs shrink-0 bg-amber-600 hover:bg-amber-700 text-white shadow-amber-200 disabled:cursor-not-allowed"
          >
            {isOpening ? <Loader2 size={14} className="animate-spin" /> : <FileEdit size={14} />}
            <span>Resolve Modifications</span>
          </button>
        </div>
      )}

      {/* History toggle */}
      <div className="pt-1 border-t border-zinc-100">
        <button
          type="button"
          onClick={() => setShowHistory(!showHistory)}
          className="text-[11px] font-semibold text-zinc-500 hover:text-zinc-800 inline-flex items-center gap-1 cursor-pointer"
        >
          <History size={12} />
          <span>{showHistory ? 'Hide Review History' : 'View Adjudication History'}</span>
        </button>

        {showHistory && (
          <div className="mt-3 space-y-2 border-l-2 border-zinc-200 pl-3">
            {stage.history.map((h) => (
              <div key={h.id} className="text-xs space-y-0.5">
                <div className="flex items-center gap-2">
                  <span className="font-bold text-zinc-900">{h.action}</span>
                  <span className="text-[10px] text-zinc-400 font-mono">{h.timestamp}</span>
                </div>
                <p className="text-[11px] text-zinc-600">{h.note}</p>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
