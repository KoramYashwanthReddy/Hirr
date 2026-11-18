import React from 'react';
import { ArrowLeft, Sparkles, Clock } from 'lucide-react';
import { StageDataModel } from '../data/verificationStages.data';
import { VerificationStageTimelineCard } from './VerificationStageTimelineCard';

interface TimelineViewProps {
  stagesData: Record<string, StageDataModel>;
  onSelectStage: (stageKey: string) => void;
  onNavigateOverview: () => void;
  onOpenGuideModal?: () => void;
}

export const VerificationTimelineView: React.FC<TimelineViewProps> = ({
  stagesData,
  onSelectStage,
  onNavigateOverview,
  onOpenGuideModal,
}) => {
  return (
    <div className="space-y-6">
      {/* Top Navigation & Breadcrumb Header */}
      <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-zinc-100 pb-4">
          <button
            type="button"
            onClick={onNavigateOverview}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold text-zinc-700 hover:text-zinc-950 bg-zinc-100 hover:bg-zinc-200 border border-zinc-200 transition-all duration-150 active:scale-[0.98] cursor-pointer"
          >
            <ArrowLeft size={13} />
            <span>Back to Stages Overview</span>
          </button>

          <div className="flex items-center gap-2">
            {onOpenGuideModal && (
              <button
                type="button"
                onClick={onOpenGuideModal}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 transition-all duration-150 active:scale-[0.98] cursor-pointer"
              >
                <Sparkles size={13} className="text-blue-600" />
                <span>Verification Guide</span>
              </button>
            )}
          </div>
        </div>

        {/* Header Description */}
        <div className="space-y-1">
          <div className="flex items-center gap-2">
            <span className="text-[10px] font-bold font-mono tracking-widest px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200 uppercase">
              AUDIT TRAIL &bull; DECISIONS
            </span>
            <span className="text-xs font-semibold text-blue-600 flex items-center gap-1">
              <Clock size={12} />
              Chronological Audit Log
            </span>
          </div>
          <h2 className="text-xl font-bold font-display text-zinc-950">
            Verification Lifecycle Timeline
          </h2>
          <p className="text-xs text-zinc-600 max-w-2xl leading-relaxed">
            Chronological audit stream detailing statutory compliance assessments, reviewer feedback,
            and verification milestones across all 6 sequential onboarding gates.
          </p>
        </div>
      </div>

      {/* Main Timeline Card */}
      <VerificationStageTimelineCard
        stagesData={stagesData}
        onSelectStage={onSelectStage}
      />
    </div>
  );
};
