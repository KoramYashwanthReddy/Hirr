import React from 'react';
import { ArrowRight, Loader2, FileCheck2, Building2, Receipt, UserCheck, MapPin, ShieldCheck } from 'lucide-react';
import { StageDataModel } from '../../data/verificationStages.data';

interface StageOverviewCardProps {
  stage: StageDataModel;
  loadingStageId: string | null;
  onSelect: (stageId: string) => void;
}

const STAGE_ICONS: Record<string, React.ElementType> = {
  stage1: Building2,
  stage2: FileCheck2,
  stage3: Receipt,
  stage4: UserCheck,
  stage5: MapPin,
  stage6: ShieldCheck,
};

export const StageOverviewCard: React.FC<StageOverviewCardProps> = ({
  stage,
  loadingStageId,
  onSelect,
}) => {
  const Icon = STAGE_ICONS[stage.stageId] || FileCheck2;
  const isDone = stage.status === 'COMPLETED';
  const isUnderReview = stage.status === 'UNDER_REVIEW';
  const isAction = stage.status === 'ACTION_REQUIRED';

  return (
    <div
      className={`bg-white rounded-2xl border p-5 shadow-xs flex flex-col justify-between transition-all hover:shadow-sm ${
        isAction
          ? 'border-amber-300 ring-1 ring-amber-300/40 bg-amber-50/10'
          : isDone
          ? 'border-emerald-200'
          : 'border-zinc-200'
      }`}
    >
      <div className="space-y-3.5">
        <div className="border-b border-zinc-100 pb-3 space-y-2">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <div
                className={`w-7 h-7 rounded-lg flex items-center justify-center shrink-0 border ${
                  isDone
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : isAction
                    ? 'bg-amber-100 text-amber-800 border-amber-300'
                    : isUnderReview
                    ? 'bg-blue-50 text-blue-700 border-blue-200'
                    : 'bg-zinc-100 text-zinc-500 border-zinc-200'
                }`}
              >
                <Icon size={14} />
              </div>
              <span className="text-[10px] font-mono font-bold text-zinc-400 uppercase tracking-wider">
                Stage 0{stage.stageNumber}
              </span>
            </div>

            <span
              className={`text-[9px] font-bold px-2 py-0.5 rounded-full uppercase tracking-wider shrink-0 border ${
                isDone
                  ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                  : isAction
                  ? 'bg-amber-100 text-amber-800 border-amber-300 animate-pulse'
                  : isUnderReview
                  ? 'bg-blue-50 text-blue-700 border-blue-200'
                  : 'bg-zinc-100 text-zinc-600 border-zinc-200'
              }`}
            >
              {stage.statusLabel}
            </span>
          </div>

          <h3 className="text-sm font-bold text-zinc-950 font-display leading-snug">
            {stage.name}
          </h3>
        </div>

        <p className="text-xs text-zinc-600 line-clamp-2 leading-relaxed min-h-[32px]">
          {stage.description}
        </p>

        <div
          className={`p-3 rounded-xl border text-[11px] space-y-1.5 ${
            isAction
              ? 'bg-amber-50/80 border-amber-200 text-amber-950'
              : isDone
              ? 'bg-emerald-50/50 border-emerald-200 text-emerald-950'
              : 'bg-zinc-50 border-zinc-200 text-zinc-700'
          }`}
        >
          <div className="flex items-center justify-between text-[10px] font-bold text-zinc-500">
            <span className="tracking-wider">ADMIN REVIEW</span>
            <span className="font-mono">{stage.reviewedAt.split('•')[0]?.trim() || 'Pending'}</span>
          </div>
          <p className="line-clamp-2 leading-snug font-medium">
            {stage.reviewNotes}
          </p>
        </div>
      </div>

      <div className="pt-3 mt-3 border-t border-zinc-100">
        <button
          type="button"
          disabled={Boolean(loadingStageId)}
          onClick={() => onSelect(stage.stageId)}
          className={`w-full inline-flex items-center justify-center gap-1.5 py-2.5 px-3 rounded-xl text-xs font-bold transition-all duration-150 active:scale-[0.98] shadow-xs cursor-pointer disabled:cursor-not-allowed ${
            isAction
              ? 'bg-amber-600 hover:bg-amber-700 text-white shadow-amber-500/20'
              : 'bg-zinc-900 hover:bg-zinc-800 text-white'
          }`}
        >
          {loadingStageId === stage.stageId ? (
            <>
              <Loader2 size={13} className="animate-spin shrink-0" />
              <span>Loading Stage 0{stage.stageNumber}...</span>
            </>
          ) : (
            <>
              <span>{isAction ? 'Resolve Modifications' : 'View Data & Review'}</span>
              <ArrowRight size={13} />
            </>
          )}
        </button>
      </div>
    </div>
  );
};
