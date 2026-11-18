import React from 'react';
import {
  LayoutGrid, Clock,
  Building2,
  FileCheck2,
  Receipt,
  UserCheck,
  MapPin,
  ShieldCheck,
  Loader2,
} from 'lucide-react';
import { VerificationTabKey } from '../types/onboarding.types';
import { STAGES_NAV_ITEMS } from '../data/verificationStages.data';

interface NavTabsProps {
  activeTab: VerificationTabKey;
  onTabChange: (tab: VerificationTabKey) => void;
  pendingCorrectionsCount?: number;
  onOpenGuideModal?: () => void;
  onOpenStageFormModal?: (stageKey: string) => void;
}

const STAGE_ICON_MAP: Record<string, React.ElementType> = {
  stage1: Building2,
  stage2: FileCheck2,
  stage3: Receipt,
  stage4: UserCheck,
  stage5: MapPin,
  stage6: ShieldCheck,
};

export const VerificationNavTabs: React.FC<NavTabsProps> = ({
  activeTab,
  onTabChange,
  onOpenStageFormModal: _onOpenStageFormModal,
}) => {
  const isOverviewActive = activeTab === 'stages' || activeTab === 'overview';
  const isTimelineActive = activeTab === 'timeline';
  const [navigatingKey, setNavigatingKey] = React.useState<string | null>(null);

  const handleNavClick = (tabKey: VerificationTabKey) => {
    if (navigatingKey) return;
    setNavigatingKey(tabKey);
    if (tabKey === 'stages') {
      onTabChange('stages');
    } else {
      onTabChange(tabKey);
    }
    setTimeout(() => setNavigatingKey(null), 350);
  };

  const modifiedStages = React.useMemo(() => {
    try {
      const raw = localStorage.getItem('hyrr_stage_modifications');
      return raw ? JSON.parse(raw) : {};
    } catch {
      return {};
    }
  }, [activeTab]);

  return (
    <div className="bg-white rounded-2xl border border-zinc-200 p-3 shadow-xs space-y-3">
      {/* Header */}
      <div className="px-2 pb-2 border-b border-zinc-100 flex items-center justify-between">
        <span className="text-[10px] font-mono font-bold text-zinc-400 uppercase tracking-wider">
          Compliance Stages
        </span>
        <span className="text-[9px] font-mono font-bold px-2 py-0.5 rounded-full bg-blue-50 text-blue-700">
          Stage 2 of 6
        </span>
      </div>

      {/* 1. All Stages Overview Button */}
      <button
        type="button"
        disabled={Boolean(navigatingKey)}
        onClick={() => handleNavClick('stages')}
        className={`w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-xs transition-all duration-150 active:scale-[0.98] text-left cursor-pointer disabled:cursor-not-allowed ${
          isOverviewActive
            ? 'bg-blue-50 text-blue-700 font-bold border border-blue-200 shadow-2xs'
            : 'text-zinc-600 hover:text-zinc-950 hover:bg-zinc-100/70 border border-transparent font-medium'
        }`}
      >
        <div className="flex items-center gap-2.5 min-w-0">
          {navigatingKey === 'stages' ? (
            <Loader2 size={15} className="animate-spin text-blue-600 shrink-0" />
          ) : (
            <LayoutGrid size={15} className={isOverviewActive ? 'text-blue-600' : 'text-zinc-400'} />
          )}
          <span className="truncate">All Stages Overview</span>
        </div>
        <span className="text-[10px] font-mono font-bold px-1.5 py-0.5 rounded bg-blue-100 text-blue-700">
          43%
        </span>
      </button>

      {/* 2. Lifecycle Timeline Button */}
      <button
        type="button"
        disabled={Boolean(navigatingKey)}
        onClick={() => handleNavClick('timeline')}
        className={`w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-xs transition-all duration-150 active:scale-[0.98] text-left cursor-pointer disabled:cursor-not-allowed ${
          isTimelineActive
            ? 'bg-blue-50 text-blue-700 font-bold border border-blue-200 shadow-2xs'
            : 'text-zinc-600 hover:text-zinc-950 hover:bg-zinc-100/70 border border-transparent font-medium'
        }`}
      >
        <div className="flex items-center gap-2.5 min-w-0">
          {navigatingKey === 'timeline' ? (
            <Loader2 size={15} className="animate-spin text-blue-600 shrink-0" />
          ) : (
            <Clock size={15} className={isTimelineActive ? 'text-blue-600' : 'text-zinc-400'} />
          )}
          <span className="truncate">Lifecycle Timeline</span>
        </div>
        <span className="text-[9px] font-mono font-bold px-1.5 py-0.5 rounded bg-zinc-100 text-zinc-600">
          Audit
        </span>
      </button>

      {/* 3. Sequential Stages 1 to 6 Buttons */}
      <div className="space-y-1 pt-1 border-t border-zinc-100">
        <div className="px-2 pb-1.5 pt-0.5 text-[10px] font-mono font-bold text-zinc-400 uppercase tracking-wider flex items-center justify-between">
          <span>Sequential Stages</span>
          <span className="text-zinc-400 font-mono text-[9px]">6 Gates</span>
        </div>

        {STAGES_NAV_ITEMS.map((st) => {
          const Icon = STAGE_ICON_MAP[st.key] || Building2;
          const isActive = activeTab === st.key;
          const isNavigating = navigatingKey === st.key;
          const isModified = Boolean(modifiedStages[st.key]);
          const isDone = st.status === 'CLEARED' && !isModified;
          const isAction = st.status === 'ACTION_REQUIRED' && !isModified;
          const isReview = st.status === 'UNDER_REVIEW' || isModified;
          const displayLabel = isModified ? 'In Review' : st.label;

          return (
            <button
              key={st.key}
              type="button"
              disabled={Boolean(navigatingKey)}
              onClick={() => handleNavClick(st.key as VerificationTabKey)}
              className={`w-full flex items-center justify-between px-3 py-2.5 rounded-xl text-xs transition-all duration-150 active:scale-[0.98] text-left cursor-pointer disabled:cursor-not-allowed ${
                isActive
                  ? 'bg-blue-50 text-blue-700 font-bold border border-blue-200 shadow-2xs'
                  : isAction
                  ? 'text-zinc-900 bg-amber-50/40 hover:bg-amber-50/70 border border-amber-200/60 font-semibold'
                  : 'text-zinc-600 hover:text-zinc-950 hover:bg-zinc-100/70 border border-transparent font-medium'
              }`}
            >
              <div className="flex items-center gap-2.5 min-w-0 flex-1">
                {isNavigating ? (
                  <Loader2 size={14} className="animate-spin text-blue-600 shrink-0" />
                ) : (
                  <Icon
                    size={14}
                    className={`shrink-0 ${
                      isActive
                        ? 'text-blue-600'
                        : isDone
                        ? 'text-emerald-600'
                        : isAction
                        ? 'text-amber-600'
                        : isReview
                        ? 'text-blue-500'
                        : 'text-zinc-400'
                    }`}
                  />
                )}
                <span className="truncate">
                  Stage {st.num}: {st.title}
                </span>
              </div>

              <span
                className={`text-[9px] font-bold px-1.5 py-0.5 rounded-full uppercase shrink-0 border ${
                  isDone
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : isAction
                    ? 'bg-amber-100 text-amber-800 border-amber-300'
                    : isReview
                    ? 'bg-blue-50 text-blue-700 border-blue-200'
                    : 'bg-zinc-100 text-zinc-500 border-zinc-200'
                }`}
              >
                {displayLabel}
              </span>
            </button>
          );
        })}
      </div>
    </div>
  );
};
