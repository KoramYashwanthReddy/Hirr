import React, { useState } from 'react';
import {
  ShieldCheck, AlertTriangle, XCircle, CheckCircle2, Clock,
  FileCheck2, User, Calendar, MessageSquare, Send, ChevronRight,
} from 'lucide-react';
import { VerificationWorkflowStageItem } from '../../../types/verification-stages.types';

export interface VerificationStageReviewCardProps {
  stage: VerificationWorkflowStageItem;
  isSubmitting: boolean;
  onReviewStage: (stageKey: string, decision: string, notes?: string) => Promise<boolean>;
}

export const VerificationStageReviewCard: React.FC<VerificationStageReviewCardProps> = ({
  stage,
  isSubmitting,
  onReviewStage,
}) => {
  const [decisionNotes, setDecisionNotes] = useState('');
  const [activeAction, setActiveAction] = useState<'APPROVE' | 'REQUEST_CHANGES' | 'REJECT' | null>(null);

  const handleActionSubmit = async (decision: 'APPROVE' | 'REQUEST_CHANGES' | 'REJECT') => {
    await onReviewStage(stage.stageKey, decision, decisionNotes.trim() || undefined);
    setDecisionNotes('');
    setActiveAction(null);
  };

  const isCompleted = stage.status === 'COMPLETED' || stage.status === 'APPROVED';
  const isRejected = stage.status === 'REJECTED';
  const isActionReq = stage.status === 'ACTION_REQUIRED';

  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-5 sm:p-6 shadow-2xs space-y-6">
      {/* 1. Stage Overview Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-4 border-b border-slate-100">
        <div>
          <div className="flex items-center gap-2">
            <span className="w-6 h-6 rounded-full bg-blue-600 text-white font-mono font-bold text-xs flex items-center justify-center shrink-0">
              {stage.sequenceOrder}
            </span>
            <h3 className="font-display font-bold text-slate-900 text-base">{stage.stageName}</h3>
          </div>
          <p className="text-xs text-slate-500 mt-1 pl-8">{stage.description}</p>
        </div>

        <div className="flex items-center gap-2 self-start sm:self-center pl-8 sm:pl-0">
          <span className={`px-2.5 py-1 rounded-full text-xs font-bold border flex items-center gap-1.5 ${
            isCompleted
              ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
              : isRejected
              ? 'bg-rose-50 text-rose-700 border-rose-200'
              : isActionReq
              ? 'bg-amber-50 text-amber-700 border-amber-200'
              : 'bg-blue-50 text-blue-700 border-blue-200'
          }`}>
            {isCompleted ? <CheckCircle2 className="w-3.5 h-3.5" /> : isRejected ? <XCircle className="w-3.5 h-3.5" /> : <Clock className="w-3.5 h-3.5" />}
            <span>{stage.status.replace(/_/g, ' ')}</span>
          </span>
        </div>
      </div>

      {/* 2. Submitted Live Data Grid */}
      <div>
        <h4 className="text-xs font-bold font-display uppercase tracking-wider text-slate-400 mb-2 flex items-center gap-1.5">
          <FileCheck2 className="w-3.5 h-3.5 text-blue-600" />
          <span>Stage Submission Dossier</span>
        </h4>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2.5 text-xs">
          {stage.stageDataMap && Object.keys(stage.stageDataMap).length > 0 ? (
            Object.entries(stage.stageDataMap).map(([k, v]) => (
              <div key={k} className="p-3 rounded-xl border border-slate-100 bg-slate-50/70">
                <div className="text-[10px] text-slate-400 uppercase font-mono font-semibold truncate">
                  {k.replace(/([A-Z])/g, ' $1').trim()}
                </div>
                <div className="font-bold text-slate-800 mt-0.5 truncate font-mono">
                  {typeof v === 'boolean' ? (v ? 'VERIFIED_TRUE' : 'FALSE') : String(v)}
                </div>
              </div>
            ))
          ) : (
            <div className="p-3 rounded-xl border border-slate-100 bg-slate-50/70 text-slate-500 text-xs col-span-2">
              Primary entity metadata registered under automated platform telemetry.
            </div>
          )}
        </div>
      </div>

      {/* 3. Reviewer & Audit Metadata */}
      {(stage.reviewerName || stage.reviewNotes || stage.reviewedAt) && (
        <div className="p-3.5 rounded-xl border border-blue-100 bg-blue-50/40 text-xs space-y-1.5">
          <div className="flex items-center gap-2 font-bold text-blue-900">
            <User className="w-3.5 h-3.5 text-blue-600" />
            <span>Audited by: {stage.reviewerName || 'Platform Compliance Officer'}</span>
            {stage.reviewedAt && (
              <span className="text-[10px] font-mono text-blue-600/70">
                • {new Date(stage.reviewedAt).toLocaleString()}
              </span>
            )}
          </div>
          {stage.reviewNotes && (
            <div className="text-[11px] text-blue-800 bg-white/70 p-2 rounded-lg border border-blue-100">
              {stage.reviewNotes}
            </div>
          )}
        </div>
      )}

      {/* 4. Stage Adjudication Controls */}
      <div className="pt-2 border-t border-slate-100 space-y-3">
        <div className="flex flex-wrap items-center gap-2.5">
          <button
            type="button"
            disabled={isSubmitting}
            onClick={() => setActiveAction(activeAction === 'APPROVE' ? null : 'APPROVE')}
            className="px-3.5 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white font-bold text-xs transition-colors cursor-pointer flex items-center gap-1.5 shadow-xs shadow-emerald-600/20 disabled:opacity-50"
          >
            <CheckCircle2 className="w-3.5 h-3.5" />
            <span>Approve Stage {stage.sequenceOrder}</span>
          </button>
          <button
            type="button"
            disabled={isSubmitting}
            onClick={() => setActiveAction(activeAction === 'REQUEST_CHANGES' ? null : 'REQUEST_CHANGES')}
            className="px-3.5 py-2 rounded-xl bg-amber-600 hover:bg-amber-700 text-white font-bold text-xs transition-colors cursor-pointer flex items-center gap-1.5 shadow-xs shadow-amber-600/20 disabled:opacity-50"
          >
            <AlertTriangle className="w-3.5 h-3.5" />
            <span>Request Information</span>
          </button>
          <button
            type="button"
            disabled={isSubmitting}
            onClick={() => setActiveAction(activeAction === 'REJECT' ? null : 'REJECT')}
            className="px-3.5 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white font-bold text-xs transition-colors cursor-pointer flex items-center gap-1.5 shadow-xs shadow-rose-600/20 disabled:opacity-50"
          >
            <XCircle className="w-3.5 h-3.5" />
            <span>Reject Stage</span>
          </button>
        </div>

        {activeAction && (
          <div className="p-4 rounded-xl border border-slate-200 bg-slate-50/70 space-y-2.5">
            <label className="block text-xs font-bold text-slate-700">
              Audit Notes for {activeAction.replace(/_/g, ' ')}
            </label>
            <textarea
              rows={2}
              value={decisionNotes}
              onChange={(e) => setDecisionNotes(e.target.value)}
              placeholder="Enter auditor review justification or requested information requirements..."
              className="w-full text-xs p-2.5 rounded-lg border border-slate-200 bg-white focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setActiveAction(null)}
                className="px-3 py-1.5 rounded-lg text-xs font-bold text-slate-600 hover:bg-slate-200"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={isSubmitting}
                onClick={() => handleActionSubmit(activeAction)}
                className="px-3.5 py-1.5 rounded-lg bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs flex items-center gap-1 cursor-pointer disabled:opacity-50"
              >
                <Send className="w-3 h-3" />
                <span>Confirm {activeAction.replace(/_/g, ' ')}</span>
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
