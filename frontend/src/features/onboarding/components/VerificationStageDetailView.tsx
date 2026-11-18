import React, { useState } from 'react';
import { LayoutGrid, Loader2 } from 'lucide-react';
import { StageDataModel } from '../data/verificationStages.data';
import { VerificationStageFilledDataCard } from './VerificationStageFilledDataCard';
import { VerificationStageAdminReviewCard } from './VerificationStageAdminReviewCard';

interface StageDetailViewProps {
  stage: StageDataModel;
  allStageIds: string[];
  onSelectStage: (stageKey: string) => void;
  onSubmitModification: (stageId: string, responseNote: string, file?: File | null) => Promise<void>;
  onOpenFormModal?: () => void;
  isUploading?: boolean;
}

export const VerificationStageDetailView: React.FC<StageDetailViewProps> = ({
  stage,
  allStageIds,
  onSelectStage,
  onSubmitModification,
  onOpenFormModal,
  isUploading = false,
}) => {
  const [navigatingTarget, setNavigatingTarget] = useState<string | null>(null);

  const handleNavigate = (targetId: string) => {
    if (navigatingTarget) return;
    setNavigatingTarget(targetId);
    onSelectStage(targetId);
    setTimeout(() => setNavigatingTarget(null), 400);
  };

  const isDone = stage.status === 'COMPLETED';
  const isAction = stage.status === 'ACTION_REQUIRED';
  const isUnderReview = stage.status === 'UNDER_REVIEW';

  return (
    <div className="space-y-6">
      {/* Stage Header Banner */}
      <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-zinc-100 pb-4">
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={Boolean(navigatingTarget)}
              onClick={() => handleNavigate('overview')}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold text-zinc-700 bg-zinc-100 hover:bg-zinc-200 transition-all duration-150 active:scale-95 cursor-pointer disabled:cursor-not-allowed"
            >
              {navigatingTarget === 'overview' ? (
                <Loader2 size={13} className="animate-spin text-zinc-600" />
              ) : (
                <LayoutGrid size={13} />
              )}
              <span>All Stages Overview</span>
            </button>
            <span className="text-zinc-300">/</span>
            <span className="text-xs font-mono font-bold text-zinc-500 uppercase">
              Stage 0{stage.stageNumber} of 0{allStageIds.length}
            </span>
          </div>

          <div className="flex items-center gap-2">
            <span
              className={`text-[10px] font-bold px-2.5 py-1 rounded-full uppercase tracking-wider border ${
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
            <span className="text-xs text-zinc-400 font-mono hidden sm:inline">
              {stage.slaText}
            </span>

            {onOpenFormModal && (
              <button
                type="button"
                onClick={onOpenFormModal}
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-bold transition-all duration-150 active:scale-95 cursor-pointer shadow-xs ${
                  isAction
                    ? 'bg-amber-600 hover:bg-amber-700 text-white shadow-amber-200'
                    : 'bg-zinc-900 hover:bg-zinc-800 text-white'
                }`}
              >
                <span>{isAction ? 'Resolve Modifications' : 'Edit / Update Form'}</span>
              </button>
            )}
          </div>
        </div>

        <div className="space-y-1.5">
          <div className="flex items-center gap-2">
            <span className="text-[10px] font-bold text-blue-700 bg-blue-50 px-2 py-0.5 rounded-md font-mono uppercase">
              {stage.category}
            </span>
          </div>
          <h2 className="text-xl font-bold font-display text-zinc-950">
            {stage.name}
          </h2>
          <p className="text-xs text-zinc-600 leading-relaxed max-w-3xl">
            {stage.description}
          </p>
        </div>
      </div>

      {/* Two core sections: 1. Admin Review & Modifications (Hirr decisions) 2. Filled Data */}
      <div className="space-y-6">
        <VerificationStageAdminReviewCard
          stage={stage}
          onOpenFormModal={onOpenFormModal}
        />

        <VerificationStageFilledDataCard
          stage={stage}
          onOpenEditModal={onOpenFormModal}
        />
      </div>
    </div>
  );
};
