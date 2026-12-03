import React from 'react';
import {
  CheckCircle2, Clock, AlertTriangle, XCircle, ShieldCheck,
  ChevronRight, ChevronLeft, Award, Sparkles,
} from 'lucide-react';
import { CompanyVerificationItem } from '../../../types/system-admin.types';
import { VerificationWorkflowStageItem } from '../../../types/verification-stages.types';
import { VerificationStageReviewCard } from './VerificationStageReviewCard';

export interface VerificationStagesStepperTabProps {
  verification: CompanyVerificationItem;
  stages: VerificationWorkflowStageItem[];
  selectedStageKey: string;
  isSubmitting: boolean;
  onSelectStage: (stageKey: string) => void;
  onReviewStage: (stageKey: string, decision: string, notes?: string) => Promise<boolean>;
  onFinalApprove: () => void;
}

export const VerificationStagesStepperTab: React.FC<VerificationStagesStepperTabProps> = ({
  verification,
  stages,
  selectedStageKey,
  isSubmitting,
  onSelectStage,
  onReviewStage,
  onFinalApprove,
}) => {
  const selectedIndex = stages.findIndex((s) => s.stageKey === selectedStageKey);
  const activeStage = stages[selectedIndex >= 0 ? selectedIndex : 0];
  const completedCount = stages.filter((s) => s.status === 'COMPLETED' || s.status === 'APPROVED').length;
  const progressPct = Math.round((completedCount / (stages.length || 1)) * 100);
  const isAllCleared = completedCount === stages.length;

  return (
    <div className="space-y-6">
      {/* 1. Header & Progress Matrix */}
      <div className="p-4 rounded-2xl bg-gradient-to-r from-blue-50/80 via-indigo-50/40 to-slate-50 border border-blue-100 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <Sparkles className="w-4 h-4 text-blue-600" />
            <h3 className="font-display font-bold text-slate-900 text-sm">
              Sequential Multi-Stage KYB Adjudication Pipeline
            </h3>
          </div>
          <p className="text-xs text-slate-600 mt-0.5">
            Progressive verification stages ensuring regulatory filing integrity, legal identity, and fraud risk clearance.
          </p>
        </div>

        <div className="flex items-center gap-3">
          <div className="text-right">
            <div className="text-[11px] font-mono font-bold text-slate-700">
              {completedCount} of {stages.length} Stages Cleared
            </div>
            <div className="text-[10px] text-slate-400 font-mono">{progressPct}% Complete</div>
          </div>
          <div className="w-16 h-2 rounded-full bg-slate-200 overflow-hidden">
            <div
              className="h-full bg-blue-600 transition-all duration-500 rounded-full"
              style={{ width: `${progressPct}%` }}
            />
          </div>
        </div>
      </div>

      {/* 2. Interactive Sequential Stepper Track */}
      <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2 select-none">
        {stages.map((stage, idx) => {
          const isSelected = stage.stageKey === activeStage?.stageKey;
          const isDone = stage.status === 'COMPLETED' || stage.status === 'APPROVED';
          const isFail = stage.status === 'REJECTED';
          const isAction = stage.status === 'ACTION_REQUIRED';

          return (
            <button
              key={stage.stageKey}
              type="button"
              onClick={() => onSelectStage(stage.stageKey)}
              className={`p-3 rounded-2xl text-left border transition-all cursor-pointer flex flex-col justify-between gap-2.5 ${
                isSelected
                  ? 'border-blue-600 bg-blue-50/60 shadow-xs ring-1 ring-blue-600'
                  : isDone
                  ? 'border-emerald-200 bg-emerald-50/30 hover:bg-emerald-50/60'
                  : isFail
                  ? 'border-rose-200 bg-rose-50/30 hover:bg-rose-50/60'
                  : isAction
                  ? 'border-amber-200 bg-amber-50/30 hover:bg-amber-50/60'
                  : 'border-slate-200/90 bg-white hover:bg-slate-50'
              }`}
            >
              <div className="flex items-center justify-between w-full">
                <span className={`w-5 h-5 rounded-full font-mono font-bold text-[10px] flex items-center justify-center ${
                  isSelected ? 'bg-blue-600 text-white' : isDone ? 'bg-emerald-600 text-white' : 'bg-slate-200 text-slate-700'
                }`}>
                  {idx + 1}
                </span>
                {isDone ? (
                  <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" />
                ) : isFail ? (
                  <XCircle className="w-3.5 h-3.5 text-rose-600" />
                ) : isAction ? (
                  <AlertTriangle className="w-3.5 h-3.5 text-amber-600" />
                ) : (
                  <Clock className="w-3.5 h-3.5 text-slate-400" />
                )}
              </div>

              <div>
                <div className="font-bold text-[11px] text-slate-800 line-clamp-1">
                  {stage.stageName.replace(/^\d+\.\s*/, '')}
                </div>
                <div className={`text-[9px] font-mono uppercase font-bold mt-0.5 ${
                  isDone ? 'text-emerald-700' : isFail ? 'text-rose-700' : isAction ? 'text-amber-700' : 'text-slate-500'
                }`}>
                  {stage.status.replace(/_/g, ' ')}
                </div>
              </div>
            </button>
          );
        })}
      </div>

      {/* 3. Selected Stage Dossier Card */}
      {activeStage && (
        <VerificationStageReviewCard
          stage={activeStage}
          isSubmitting={isSubmitting}
          onReviewStage={onReviewStage}
        />
      )}

      {/* 4. Stepper Navigation & Authoritative Activation Footer */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pt-2">
        <div className="flex items-center gap-2">
          <button
            type="button"
            disabled={selectedIndex <= 0}
            onClick={() => onSelectStage(stages[selectedIndex - 1].stageKey)}
            className="px-3 py-1.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-bold text-slate-700 flex items-center gap-1 cursor-pointer disabled:opacity-40"
          >
            <ChevronLeft className="w-3.5 h-3.5" />
            <span>Previous Stage</span>
          </button>
          <button
            type="button"
            disabled={selectedIndex >= stages.length - 1}
            onClick={() => onSelectStage(stages[selectedIndex + 1].stageKey)}
            className="px-3 py-1.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-bold text-slate-700 flex items-center gap-1 cursor-pointer disabled:opacity-40"
          >
            <span>Next Stage</span>
            <ChevronRight className="w-3.5 h-3.5" />
          </button>
        </div>

        <div className="flex items-center gap-3">
          <button
            type="button"
            disabled={isSubmitting || verification.status === 'APPROVED'}
            onClick={onFinalApprove}
            className="px-4 py-2 rounded-xl bg-gradient-to-r from-emerald-600 to-teal-700 hover:from-emerald-700 hover:to-teal-800 text-white font-bold text-xs flex items-center gap-2 shadow-sm shadow-emerald-600/20 cursor-pointer disabled:opacity-50"
          >
            <ShieldCheck className="w-4 h-4" />
            <span>
              {verification.status === 'APPROVED' ? 'Organization Verified & Active' : 'Authorize Full KYB Activation'}
            </span>
          </button>
        </div>
      </div>
    </div>
  );
};
