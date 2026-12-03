import React, { useState } from 'react';
import {
  CheckCircle2, Clock, AlertTriangle, ArrowRight, ShieldCheck,
  FileCheck2, Building2, Receipt, UserCheck, MapPin, Sparkles, Loader2,
} from 'lucide-react';
import { StageDataModel } from '../data/verificationStages.data';

interface StageOverviewViewProps {
  stagesData: Record<string, StageDataModel>;
  onSelectStage: (stageKey: string) => void;
  onOpenGuideModal?: () => void;
  onNavigateTimeline?: () => void;
  onActivateWorkspace?: () => void;
}

const STAGE_ICONS: Record<string, React.ElementType> = {
  stage1: Building2, stage2: FileCheck2, stage3: Receipt, stage4: UserCheck, stage5: MapPin, stage6: ShieldCheck,
};

export const VerificationStageOverviewView: React.FC<StageOverviewViewProps> = ({
  stagesData,
  onSelectStage,
  onOpenGuideModal,
  onNavigateTimeline,
  onActivateWorkspace,
}) => {
  const [loadingStageId, setLoadingStageId] = useState<string | null>(null);

  const handleStageSelect = (stageId: string) => {
    if (loadingStageId) return;
    setLoadingStageId(stageId);
    onSelectStage(stageId);
    setTimeout(() => setLoadingStageId(null), 400);
  };

  const stageList = Object.values(stagesData).sort((a, b) => a.stageNumber - b.stageNumber);
  const completedCount = stageList.filter((s) => s.status === 'COMPLETED').length;
  const underReviewCount = stageList.filter((s) => s.status === 'UNDER_REVIEW').length;
  const actionRequiredCount = stageList.filter((s) => s.status === 'ACTION_REQUIRED').length;
  const pendingCount = stageList.filter((s) => s.status === 'PENDING' || s.status === 'LOCKED').length;
  const progressPercent = Math.round((completedCount / stageList.length) * 100);

  return (
    <div className="space-y-6">
      {/* High-level status KPI header */}
      <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs space-y-5">
        <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4 border-b border-zinc-100 pb-5">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <span className="text-[10px] font-bold font-mono tracking-widest px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200 uppercase">
                COMPLIANCE TELEMETRY
              </span>
              <span className="text-xs font-semibold text-emerald-600 flex items-center gap-1">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse" /> Live Verification Status
              </span>
            </div>
            <h2 className="text-xl font-bold font-display text-zinc-950">Statutory Workflow Stages Overview</h2>
            <p className="text-xs text-zinc-600 max-w-2xl leading-relaxed">
              Consolidated real-time status across all 6 sequential enterprise compliance stages.
            </p>
          </div>

          <div className="flex items-center gap-2.5 shrink-0">
            {onNavigateTimeline && (
              <button type="button" onClick={onNavigateTimeline} className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-semibold text-zinc-700 bg-zinc-100 hover:bg-zinc-200 border border-zinc-200 transition-all cursor-pointer">
                <Clock size={13} className="text-zinc-600" /> <span>Lifecycle Timeline &rarr;</span>
              </button>
            )}
            {onOpenGuideModal && (
              <button type="button" onClick={onOpenGuideModal} className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 border border-blue-200 transition-all cursor-pointer">
                <Sparkles size={13} className="text-blue-600" /> <span>Verification Guide</span>
              </button>
            )}
          </div>
        </div>

        {/* Metric Badges */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
          <div className="p-3.5 rounded-xl bg-emerald-50/50 border border-emerald-200 flex items-center justify-between">
            <div>
              <span className="text-[11px] font-medium text-emerald-800 block">Completed</span>
              <span className="text-lg font-bold font-display text-emerald-950">{completedCount} Stages</span>
            </div>
            <CheckCircle2 size={18} className="text-emerald-600" />
          </div>
          <div className="p-3.5 rounded-xl bg-amber-50/50 border border-amber-200 flex items-center justify-between">
            <div>
              <span className="text-[11px] font-medium text-amber-800 block">Actions Required</span>
              <span className="text-lg font-bold font-display text-amber-950">{actionRequiredCount} Action</span>
            </div>
            <AlertTriangle size={18} className="text-amber-500 animate-pulse" />
          </div>
          <div className="p-3.5 rounded-xl bg-blue-50/50 border border-blue-200 flex items-center justify-between">
            <div>
              <span className="text-[11px] font-medium text-blue-800 block">Pending &amp; In Review</span>
              <span className="text-lg font-bold font-display text-blue-950">{underReviewCount + pendingCount} Stages</span>
            </div>
            <Clock size={18} className="text-blue-600" />
          </div>
          <div className="p-3.5 rounded-xl bg-zinc-50 border border-zinc-200 flex items-center justify-between">
            <div>
              <span className="text-[11px] font-medium text-zinc-500 block">Overall Progress</span>
              <span className="text-lg font-bold font-display text-zinc-950">{progressPercent}%</span>
            </div>
            <div className="w-9 h-9 rounded-xl bg-blue-100/70 text-blue-700 flex items-center justify-center font-bold text-xs font-mono">
              {completedCount}/{stageList.length}
            </div>
          </div>
        </div>

        {/* 100% Verification Completion Activation Alert */}
        {(progressPercent === 100 || completedCount >= stageList.length) && onActivateWorkspace && (
          <div className="p-4 rounded-2xl bg-gradient-to-r from-emerald-600 via-teal-600 to-emerald-700 text-white flex flex-col sm:flex-row sm:items-center justify-between gap-3 shadow-md animate-in fade-in duration-300">
            <div className="flex items-center gap-3">
              <div className="w-9 h-9 rounded-xl bg-white/20 backdrop-blur-xs flex items-center justify-center shrink-0 border border-white/30">
                <CheckCircle2 size={20} className="text-white" />
              </div>
              <div className="space-y-0.5">
                <h4 className="text-sm font-bold font-display text-white">100% Verification Clearances Completed!</h4>
                <p className="text-xs text-emerald-100">All 6 statutory compliance stages are verified. Select your plan, configure roles, and secure your credentials.</p>
              </div>
            </div>
            <button
              type="button"
              onClick={onActivateWorkspace}
              className="px-4 py-2 rounded-xl text-xs font-bold bg-white text-emerald-950 hover:bg-emerald-50 shadow-xs cursor-pointer shrink-0 transition-all"
            >
              Configure Plan &amp; Role &rarr;
            </button>
          </div>
        )}
      </div>

      {/* Grid of All 6 Stage Cards */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        {stageList.map((stage) => {
          const Icon = STAGE_ICONS[stage.stageId] || FileCheck2;
          const isDone = stage.status === 'COMPLETED';
          const isAction = stage.status === 'ACTION_REQUIRED';
          const isUnderReview = stage.status === 'UNDER_REVIEW';

          return (
            <div
              key={stage.stageId}
              className={`bg-white rounded-2xl border p-5 shadow-xs flex flex-col justify-between transition-all hover:shadow-sm ${
                isAction ? 'border-amber-300 ring-1 ring-amber-300/40 bg-amber-50/10' : isDone ? 'border-emerald-200' : 'border-zinc-200'
              }`}
            >
              <div className="space-y-3.5">
                <div className="border-b border-zinc-100 pb-3 space-y-2">
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2">
                      <div className={`w-7 h-7 rounded-lg flex items-center justify-center shrink-0 border ${
                        isDone ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : isAction ? 'bg-amber-100 text-amber-800 border-amber-300' : isUnderReview ? 'bg-blue-50 text-blue-700 border-blue-200' : 'bg-zinc-100 text-zinc-500 border-zinc-200'
                      }`}>
                        <Icon size={14} />
                      </div>
                      <span className="text-[10px] font-mono font-bold text-zinc-400 uppercase tracking-wider">Stage 0{stage.stageNumber}</span>
                    </div>
                    <span className={`text-[9px] font-bold px-2 py-0.5 rounded-full uppercase tracking-wider shrink-0 border ${
                      isDone ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : isAction ? 'bg-amber-100 text-amber-800 border-amber-300 animate-pulse' : isUnderReview ? 'bg-blue-50 text-blue-700 border-blue-200' : 'bg-zinc-100 text-zinc-600 border-zinc-200'
                    }`}>
                      {stage.statusLabel}
                    </span>
                  </div>
                  <h3 className="text-sm font-bold text-zinc-950 font-display leading-snug">{stage.name}</h3>
                </div>

                <p className="text-xs text-zinc-600 line-clamp-2 leading-relaxed min-h-[32px]">{stage.description}</p>

                <div className={`p-3 rounded-xl border text-[11px] space-y-1.5 ${
                  isAction ? 'bg-amber-50/80 border-amber-200 text-amber-950' : isDone ? 'bg-emerald-50/50 border-emerald-200 text-emerald-950' : 'bg-zinc-50 border-zinc-200 text-zinc-700'
                }`}>
                  <div className="flex items-center justify-between text-[10px] font-bold text-zinc-500">
                    <span className="tracking-wider">ADMIN REVIEW</span>
                    <span className="font-mono">{stage.reviewedAt.split('•')[0]?.trim() || 'Pending'}</span>
                  </div>
                  <p className="line-clamp-2 leading-snug font-medium">{stage.reviewNotes}</p>
                </div>
              </div>

              <div className="pt-3 mt-3 border-t border-zinc-100">
                <button
                  type="button"
                  disabled={Boolean(loadingStageId)}
                  onClick={() => handleStageSelect(stage.stageId)}
                  className={`w-full inline-flex items-center justify-center gap-1.5 py-2.5 px-3 rounded-xl text-xs font-bold transition-all duration-150 active:scale-[0.98] shadow-xs cursor-pointer disabled:cursor-not-allowed ${
                    isAction ? 'bg-amber-600 hover:bg-amber-700 text-white shadow-amber-500/20' : 'bg-zinc-900 hover:bg-zinc-800 text-white'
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
        })}
      </div>
    </div>
  );
};
