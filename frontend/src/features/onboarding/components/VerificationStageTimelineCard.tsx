import React, { useState } from 'react';
import { CheckCircle2, Clock, AlertTriangle, Shield, ArrowRight, Loader2 } from 'lucide-react';
import { StageDataModel } from '../data/verificationStages.data';

interface TimelineCardProps {
  stagesData: Record<string, StageDataModel>;
  onSelectStage: (stageKey: string) => void;
}

export const VerificationStageTimelineCard: React.FC<TimelineCardProps> = ({
  stagesData,
  onSelectStage,
}) => {
  const [navigatingStageId, setNavigatingStageId] = useState<string | null>(null);

  const handleStageClick = (stageId: string) => {
    if (navigatingStageId) return;
    setNavigatingStageId(stageId);
    onSelectStage(stageId);
    setTimeout(() => setNavigatingStageId(null), 400);
  };

  const stageList = Object.values(stagesData).sort((a, b) => a.stageNumber - b.stageNumber);

  return (
    <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 border-b border-zinc-100 pb-3">
        <div>
          <span className="text-[10px] font-mono font-bold text-zinc-400 uppercase tracking-wider">
            Audit Milestones &amp; Decisions
          </span>
          <h3 className="text-sm font-bold text-zinc-950 font-display">
            Verification Lifecycle Timeline
          </h3>
        </div>
        <span className="text-[10px] font-mono font-bold px-2.5 py-1 rounded-full bg-blue-50 text-blue-700 border border-blue-200">
          Target SLA &lt; 48h &bull; Decision On Track
        </span>
      </div>

      <div className="relative pl-6 space-y-4 before:absolute before:left-2.5 before:top-2 before:bottom-2 before:w-0.5 before:bg-zinc-200">
        {stageList.map((st) => {
          const isDone = st.status === 'COMPLETED';
          const isAction = st.status === 'ACTION_REQUIRED';
          const isReview = st.status === 'UNDER_REVIEW';

          return (
            <div key={st.stageId} className="relative">
              {/* Timeline Indicator Dot */}
              <div
                className={`absolute -left-6 top-1 w-5 h-5 rounded-full flex items-center justify-center border-2 bg-white ${
                  isDone
                    ? 'border-emerald-500 text-emerald-600'
                    : isAction
                    ? 'border-amber-500 text-amber-600 ring-2 ring-amber-100'
                    : isReview
                    ? 'border-blue-500 text-blue-600'
                    : 'border-zinc-300 text-zinc-400'
                }`}
              >
                {isDone ? (
                  <CheckCircle2 size={11} />
                ) : isAction ? (
                  <AlertTriangle size={11} />
                ) : isReview ? (
                  <Clock size={11} />
                ) : (
                  <Shield size={10} />
                )}
              </div>

              {/* Timeline Card */}
              <div className="bg-zinc-50/70 hover:bg-zinc-50 p-3 rounded-xl border border-zinc-200 transition-all space-y-1">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-bold text-zinc-900">
                      Stage 0{st.stageNumber}: {st.name}
                    </span>
                    <span
                      className={`text-[9px] font-bold px-1.5 py-0.5 rounded-full uppercase border ${
                        isDone
                          ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                          : isAction
                          ? 'bg-amber-100 text-amber-800 border-amber-300 animate-pulse'
                          : isReview
                          ? 'bg-blue-50 text-blue-700 border-blue-200'
                          : 'bg-zinc-100 text-zinc-500 border-zinc-200'
                      }`}
                    >
                      {st.statusLabel}
                    </span>
                  </div>
                  <span className="text-[10px] font-mono text-zinc-400">
                    {st.reviewedAt.split('•')[0]?.trim() || 'Pending Queue'}
                  </span>
                </div>

                <p className="text-[11px] text-zinc-600 leading-relaxed">
                  {st.reviewNotes}
                </p>

                <div className="pt-1 flex items-center justify-between">
                  <span className="text-[10px] text-zinc-400 font-medium">
                    Reviewer: {st.reviewerName}
                  </span>
                  <button
                    type="button"
                    disabled={Boolean(navigatingStageId)}
                    onClick={() => handleStageClick(st.stageId)}
                    className={`inline-flex items-center gap-1 text-[11px] font-bold cursor-pointer transition-all duration-150 active:scale-95 disabled:cursor-not-allowed ${
                      isAction
                        ? 'text-amber-700 hover:text-amber-800 underline'
                        : 'text-blue-600 hover:text-blue-700'
                    }`}
                  >
                    {navigatingStageId === st.stageId ? (
                      <>
                        <Loader2 size={11} className="animate-spin text-blue-600 shrink-0" />
                        <span>Opening...</span>
                      </>
                    ) : (
                      <>
                        <span>{isAction ? 'Resolve Modifications on Stage 02' : 'View Stage Details'}</span>
                        <ArrowRight size={11} />
                      </>
                    )}
                  </button>
                </div>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
