import React from 'react';
import {
  ListOrdered,
  ArrowRight,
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
} from 'lucide-react';
import { VerificationTabKey } from '../types/onboarding.types';

interface OverviewStagesCardProps {
  onNavigateTab: (tab: VerificationTabKey) => void;
}

const STAGES_SUMMARY = [
  { id: 'stage1', num: '01', title: 'Identity & Brand', status: 'CLEARED', label: 'Cleared', icon: Building2 },
  { id: 'stage2', num: '02', title: 'Registration', status: 'ACTION_REQUIRED', label: 'Modifications', icon: FileCheck2 },
  { id: 'stage3', num: '03', title: 'Tax Clearance', status: 'UNDER_REVIEW', label: 'In Review', icon: Receipt },
  { id: 'stage4', num: '04', title: 'Signatory', status: 'CLEARED', label: 'Cleared', icon: UserCheck },
  { id: 'stage5', num: '05', title: 'Premises Proof', status: 'UNDER_REVIEW', label: 'In Review', icon: MapPin },
  { id: 'stage6', num: '06', title: 'Commercial License', status: 'PENDING', label: 'Pending', icon: ShieldCheck },
];

export const VerificationOverviewStagesCard: React.FC<OverviewStagesCardProps> = ({
  onNavigateTab,
}) => {
  return (
    <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-zinc-100 pb-3">
        <div className="flex items-center gap-2.5">
          <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center shrink-0">
            <ListOrdered size={16} />
          </div>
          <div>
            <h3 className="text-sm font-bold text-zinc-900 font-display">
              Statutory Workflow Stages Status
            </h3>
            <p className="text-[11px] text-zinc-500">Live progress across 6 verification clearance gates</p>
          </div>
        </div>

        <button
          type="button"
          onClick={() => onNavigateTab('stages')}
          className="inline-flex items-center gap-1.5 text-xs font-bold text-blue-600 hover:text-blue-700 cursor-pointer"
        >
          <span>Open Interactive Stages</span>
          <ArrowRight size={13} />
        </button>
      </div>

      {/* 6 Stage Buttons / Pills Grid */}
      <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-2.5">
        {STAGES_SUMMARY.map((st) => {
          const Icon = st.icon;
          const isCleared = st.status === 'CLEARED';
          const isAction = st.status === 'ACTION_REQUIRED';
          const isReview = st.status === 'UNDER_REVIEW';

          return (
            <button
              key={st.id}
              type="button"
              onClick={() => onNavigateTab('stages')}
              className={`p-3 rounded-xl border text-left transition-all cursor-pointer flex flex-col justify-between hover:shadow-2xs ${
                isAction
                  ? 'bg-amber-50/40 border-amber-300 ring-1 ring-amber-300/40'
                  : isCleared
                  ? 'bg-emerald-50/30 border-emerald-200'
                  : isReview
                  ? 'bg-blue-50/30 border-blue-200'
                  : 'bg-zinc-50 border-zinc-200 opacity-80'
              }`}
            >
              <div className="flex items-center justify-between mb-2">
                <span className="text-[10px] font-mono font-bold text-zinc-400">{st.num}</span>
                {isCleared ? (
                  <CheckCircle2 size={13} className="text-emerald-600" />
                ) : isAction ? (
                  <AlertTriangle size={13} className="text-amber-500 animate-pulse" />
                ) : isReview ? (
                  <Clock size={13} className="text-blue-600 animate-pulse" />
                ) : (
                  <Lock size={12} className="text-zinc-300" />
                )}
              </div>

              <div>
                <p className="text-xs font-bold text-zinc-900 truncate">{st.title}</p>
                <span
                  className={`text-[10px] font-semibold block mt-0.5 ${
                    isAction
                      ? 'text-amber-700 font-bold'
                      : isCleared
                      ? 'text-emerald-700'
                      : isReview
                      ? 'text-blue-600'
                      : 'text-zinc-400'
                  }`}
                >
                  {st.label}
                </span>
              </div>
            </button>
          );
        })}
      </div>

      <div className="pt-2 text-[11px] text-zinc-500 flex flex-wrap items-center justify-between border-t border-zinc-100 gap-2">
        <span className="flex items-center gap-1.5">
          <span className="w-2 h-2 rounded-full bg-amber-500 animate-ping" />
          <span>Stage 02 requires updated incorporation evidence</span>
        </span>
        <button
          type="button"
          onClick={() => onNavigateTab('stages')}
          className="text-xs font-semibold text-zinc-700 hover:text-zinc-950 underline"
        >
          View stage reviews &rarr;
        </button>
      </div>
    </div>
  );
};
