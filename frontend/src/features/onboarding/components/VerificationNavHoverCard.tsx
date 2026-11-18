import React from 'react';
import { VerificationTabKey } from '../types/onboarding.types';

interface HoverCardProps {
  item: {
    key: string;
    num: string;
    title: string;
    label: string;
    status: string;
    remark: string;
  };
  onSelect: (tab: VerificationTabKey) => void;
  onOpenFormModal?: (key: string) => void;
}

export const VerificationNavHoverCard: React.FC<HoverCardProps> = ({
  item,
  onSelect,
  onOpenFormModal,
}) => {
  const isDone = item.status === 'CLEARED';
  const isAction = item.status === 'ACTION_REQUIRED';

  return (
    <div className="hidden lg:block absolute left-full ml-2.5 top-0 z-50 w-64 bg-zinc-950 text-white rounded-xl p-3 shadow-2xl border border-zinc-800 text-xs space-y-2 pointer-events-auto animate-in fade-in duration-150">
      <div className="flex items-center justify-between border-b border-zinc-800 pb-1.5">
        <span className="text-[10px] font-mono text-zinc-400 uppercase font-bold">
          Stage {item.num} Review
        </span>
        <span
          className={`text-[9px] font-bold px-1.5 py-0.5 rounded ${
            isDone
              ? 'bg-emerald-950 text-emerald-400'
              : isAction
              ? 'bg-amber-950 text-amber-400'
              : 'bg-blue-950 text-blue-400'
          }`}
        >
          {item.label}
        </span>
      </div>
      <p className="text-[11px] text-zinc-300 leading-snug">{item.remark}</p>
      <div className="pt-1 flex items-center justify-between">
        <button
          type="button"
          onClick={() => onSelect(item.key as VerificationTabKey)}
          className="text-[10px] font-bold text-blue-400 hover:text-blue-300 cursor-pointer"
        >
          View Review &rarr;
        </button>
        {onOpenFormModal && (
          <button
            type="button"
            onClick={() => {
              onSelect(item.key as VerificationTabKey);
              onOpenFormModal(item.key);
            }}
            className="text-[10px] font-bold text-amber-400 hover:text-amber-300 cursor-pointer"
          >
            Edit Stage Data ↗
          </button>
        )}
      </div>
    </div>
  );
};
