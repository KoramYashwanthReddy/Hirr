import React from 'react';
import {
  LayoutGrid,
  CheckCircle2,
  Clock,
  AlertTriangle,
  Lock,
  Building2,
  FileCheck2,
  Receipt,
  UserCheck,
  MapPin,
  ShieldCheck,
  Sparkles,
} from 'lucide-react';
import { StageDataModel } from '../data/verificationStages.data';

interface StagesSidebarProps {
  stagesData: Record<string, StageDataModel>;
  stageKeys: readonly string[];
  selectedKey: string;
  onSelectStage: (stageKey: string) => void;
  onOpenGuideModal?: () => void;
}

const STAGE_ICONS: Record<string, React.ElementType> = {
  stage1: Building2,
  stage2: FileCheck2,
  stage3: Receipt,
  stage4: UserCheck,
  stage5: MapPin,
  stage6: ShieldCheck,
};

export const VerificationStagesSidebar: React.FC<StagesSidebarProps> = ({
  stagesData,
  stageKeys,
  selectedKey,
  onSelectStage,
  onOpenGuideModal,
}) => {
  return (
    <aside className="w-full lg:w-72 shrink-0 space-y-3">
      <div className="bg-white rounded-2xl border border-zinc-200 p-3 sm:p-4 shadow-xs space-y-2">
        <div className="px-2 pt-1 pb-2 border-b border-zinc-100 flex items-center justify-between">
          <div>
            <span className="text-[10px] font-mono font-bold text-zinc-400 uppercase tracking-wider block">
              Workflow Navigation
            </span>
            <h3 className="text-xs font-bold text-zinc-900 font-display">Compliance Stages</h3>
          </div>
          <span className="text-[9px] font-mono font-bold px-2 py-0.5 rounded bg-blue-50 text-blue-700">
            Stage 2/6
          </span>
        </div>

        {/* Overview Button */}
        <button
          type="button"
          onClick={() => onSelectStage('overview')}
          className={`w-full text-left p-3 rounded-xl border transition-all cursor-pointer flex items-center justify-between ${
            selectedKey === 'overview'
              ? 'border-blue-600 bg-blue-50/70 ring-1 ring-blue-600 font-bold shadow-2xs'
              : 'border-zinc-200 bg-white hover:bg-zinc-50'
          }`}
        >
          <div className="flex items-center gap-2.5">
            <div className="w-7 h-7 rounded-lg bg-blue-100 text-blue-700 flex items-center justify-center shrink-0">
              <LayoutGrid size={14} />
            </div>
            <div>
              <p className="text-xs font-bold text-zinc-900">All Stages Overview</p>
              <p className="text-[10px] text-zinc-500">Progress dashboard &amp; SLA</p>
            </div>
          </div>
          <span className="text-[10px] font-mono font-bold px-2 py-0.5 rounded-full bg-blue-100 text-blue-700">
            43%
          </span>
        </button>

        {/* Stages 1 to 6 Vertical Buttons */}
        <div className="space-y-1.5 pt-1">
          {stageKeys.map((k) => {
            const st = stagesData[k];
            if (!st) return null;
            const isSelected = selectedKey === k;
            const Icon = STAGE_ICONS[k] || Building2;
            const isDone = st.status === 'COMPLETED';
            const isAction = st.status === 'ACTION_REQUIRED';
            const isReview = st.status === 'UNDER_REVIEW';

            return (
              <button
                key={k}
                type="button"
                onClick={() => onSelectStage(k)}
                className={`w-full text-left p-2.5 rounded-xl border transition-all cursor-pointer flex items-center justify-between ${
                  isSelected
                    ? 'border-blue-600 bg-blue-50/70 ring-1 ring-blue-600 font-bold shadow-2xs'
                    : isAction
                    ? 'border-amber-300 bg-amber-50/30 hover:bg-amber-50/50'
                    : 'border-zinc-200 bg-white hover:bg-zinc-50'
                }`}
              >
                <div className="flex items-center gap-2.5 min-w-0">
                  <div
                    className={`w-7 h-7 rounded-lg flex items-center justify-center shrink-0 border ${
                      isDone
                        ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                        : isAction
                        ? 'bg-amber-50 text-amber-700 border-amber-300'
                        : isReview
                        ? 'bg-blue-50 text-blue-700 border-blue-200'
                        : 'bg-zinc-100 text-zinc-400 border-zinc-200'
                    }`}
                  >
                    <Icon size={13} />
                  </div>
                  <div className="min-w-0">
                    <span className="text-[9px] font-mono font-bold text-zinc-400 block uppercase">
                      Stage 0{st.stageNumber}
                    </span>
                    <p className="text-xs font-bold text-zinc-900 truncate">{st.shortName.replace(/^\d+\s*/, '')}</p>
                  </div>
                </div>

                <span
                  className={`text-[9px] font-bold px-2 py-0.5 rounded-full uppercase shrink-0 border ${
                    isDone
                      ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                      : isAction
                      ? 'bg-amber-100 text-amber-800 border-amber-300 animate-pulse'
                      : isReview
                      ? 'bg-blue-50 text-blue-700 border-blue-200'
                      : 'bg-zinc-100 text-zinc-500 border-zinc-200'
                  }`}
                >
                  {isAction ? 'Action' : isDone ? 'Cleared' : isReview ? 'Review' : 'Pending'}
                </span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Guide Quick Launcher */}
      {onOpenGuideModal && (
        <button
          type="button"
          onClick={onOpenGuideModal}
          className="w-full p-3 rounded-xl bg-blue-50/60 hover:bg-blue-50 border border-blue-200 text-left transition-all cursor-pointer flex items-center justify-between"
        >
          <div className="flex items-center gap-2">
            <Sparkles size={14} className="text-blue-600" />
            <span className="text-xs font-bold text-blue-700">Verification Guide</span>
          </div>
          <span className="text-[10px] font-mono text-blue-600">&lt; 48h SLA</span>
        </button>
      )}
    </aside>
  );
};
