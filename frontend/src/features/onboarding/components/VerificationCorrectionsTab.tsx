import React, { useState } from 'react';
import { AlertTriangle, Send, CheckCircle2, MessageSquare } from 'lucide-react';
import { VerificationCorrectionItem, VerificationTabKey } from '../types/onboarding.types';
import { verificationWorkspaceApi } from '../api/verification.api';
import { VerificationContextGuide } from './VerificationContextGuide';

interface CorrectionsTabProps {
  corrections: VerificationCorrectionItem[];
  companyId: string | number | null;
  onRefresh: () => void;
  onNavigateTab?: (tab: VerificationTabKey) => void;
  onOpenGuideModal?: () => void;
}

export const VerificationCorrectionsTab: React.FC<CorrectionsTabProps> = ({
  corrections,
  companyId,
  onRefresh,
  onNavigateTab,
  onOpenGuideModal,
}) => {
  const [activeCorrectionId, setActiveCorrectionId] = useState<string | number | null>(null);
  const [responseText, setResponseText] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const handleRespond = async (correctionId: string | number) => {
    if (!companyId || !responseText.trim()) return;
    setIsSubmitting(true);
    await verificationWorkspaceApi.respondToCorrection(companyId, correctionId, responseText);
    setIsSubmitting(false);
    setResponseText('');
    setActiveCorrectionId(null);
    onRefresh();
  };

  return (
    <div className="space-y-6">
      <VerificationContextGuide
        pageTitle="Reviewer Feedback & Clarifications"
        purpose="Review specific questions, document revisions, or supplementary proof requested by HirrApp compliance officers."
        actionRequired="If corrections are requested, click 'Provide Response / Clarification', submit your explanation, and reference any newly uploaded evidence."
        tip="Resolving reviewer feedback promptly ensures compliance officers can clear your case without SLA delays."
        onOpenFullGuide={onOpenGuideModal || (onNavigateTab ? () => onNavigateTab('guide') : undefined)}
      />

      <div className="bg-white rounded-2xl border border-zinc-200 p-6 shadow-xs space-y-6">
      <div className="border-b border-zinc-100 pb-4">
        <span className="text-[10px] font-mono text-zinc-400 uppercase tracking-wider">Compliance Feedback</span>
        <h3 className="text-lg font-bold text-zinc-900 font-display flex items-center gap-2">
          <AlertTriangle size={18} className="text-amber-500" />
          <span>Reviewer Corrections &amp; Clarification Requests</span>
        </h3>
        <p className="text-xs text-zinc-500">Items flagged by Hirr compliance officers during verification review.</p>
      </div>

      {corrections.length === 0 ? (
        <div className="text-center py-12 space-y-2">
          <div className="w-10 h-10 rounded-full bg-emerald-50 text-emerald-600 flex items-center justify-center mx-auto">
            <CheckCircle2 size={20} />
          </div>
          <p className="text-xs font-semibold text-zinc-700">No active corrections requested</p>
          <p className="text-[11px] text-zinc-400">All submitted documents and profile fields have passed initial checks.</p>
        </div>
      ) : (
        <div className="space-y-4">
          {corrections.map((item) => {
            const isResponding = activeCorrectionId === item.id;
            const isResolved = item.status === 'RESOLVED';
            return (
              <div key={item.id} className="p-4 rounded-xl border border-zinc-200 bg-zinc-50/50 space-y-3 text-xs">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <span className="font-bold text-zinc-900">{item.title}</span>
                    {item.stageKey && (
                      <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-zinc-200/60 text-zinc-600">
                        {item.stageKey}
                      </span>
                    )}
                  </div>
                  <span
                    className={`px-2.5 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider ${
                      isResolved
                        ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                        : 'bg-amber-50 text-amber-700 border border-amber-200'
                    }`}
                  >
                    {item.status}
                  </span>
                </div>

                {item.description && <p className="text-zinc-600 leading-relaxed">{item.description}</p>}

                {item.reviewerNotes && (
                  <div className="p-3 rounded-lg bg-white border border-amber-200/80 text-[11px] text-amber-900 space-y-1">
                    <span className="font-bold block">Reviewer Feedback:</span>
                    <p>{item.reviewerNotes}</p>
                  </div>
                )}

                {item.companyResponse && (
                  <div className="p-3 rounded-lg bg-blue-50/50 border border-blue-200 text-[11px] text-blue-900 space-y-1">
                    <span className="font-bold block">Your Submitted Response:</span>
                    <p>{item.companyResponse}</p>
                  </div>
                )}

                {!isResolved && !item.companyResponse && (
                  <div>
                    {!isResponding ? (
                      <button
                        type="button"
                        onClick={() => {
                          setActiveCorrectionId(item.id);
                          setResponseText('');
                        }}
                        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold text-zinc-700 bg-white hover:bg-zinc-100 border border-zinc-200 cursor-pointer"
                      >
                        <MessageSquare size={13} />
                        <span>Provide Response / Clarification</span>
                      </button>
                    ) : (
                      <div className="space-y-2 pt-2">
                        <textarea
                          value={responseText}
                          onChange={(e) => setResponseText(e.target.value)}
                          placeholder="Provide explanation, updated entity details, or reference uploaded documents..."
                          rows={3}
                          className="w-full text-xs p-3 rounded-xl border border-zinc-200 bg-white focus:outline-none focus:ring-1 focus:ring-blue-500"
                        />
                        <div className="flex items-center gap-2">
                          <button
                            type="button"
                            onClick={() => handleRespond(item.id)}
                            disabled={isSubmitting || !responseText.trim()}
                            className="inline-flex items-center gap-1.5 px-4 py-1.5 rounded-lg text-xs font-bold text-white bg-zinc-900 hover:bg-zinc-800 disabled:opacity-50 cursor-pointer"
                          >
                            <Send size={13} />
                            <span>{isSubmitting ? 'Submitting...' : 'Send Response'}</span>
                          </button>
                          <button
                            type="button"
                            onClick={() => setActiveCorrectionId(null)}
                            className="px-3 py-1.5 text-xs text-zinc-500 hover:text-zinc-800 cursor-pointer"
                          >
                            Cancel
                          </button>
                        </div>
                      </div>
                    )}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  </div>
  );
};
