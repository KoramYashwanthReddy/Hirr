import React, { useState } from 'react';
import { Compass, HelpCircle, ChevronDown, ChevronUp, ArrowRight, Lightbulb } from 'lucide-react';

interface ContextGuideProps {
  pageTitle: string;
  purpose: string;
  actionRequired: string;
  tip?: string;
  onOpenFullGuide?: () => void;
}

export const VerificationContextGuide: React.FC<ContextGuideProps> = ({
  pageTitle,
  purpose,
  actionRequired,
  tip,
  onOpenFullGuide,
}) => {
  const [isExpanded, setIsExpanded] = useState(true);

  return (
    <div className="bg-blue-50/40 rounded-2xl border border-blue-200/70 p-4 shadow-2xs space-y-2.5">
      <div className="flex items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <div className="w-6 h-6 rounded-lg bg-blue-100 text-blue-700 flex items-center justify-center shrink-0">
            <Compass size={14} />
          </div>
          <div>
            <span className="text-[10px] font-bold uppercase tracking-wider text-blue-700 font-mono">
              Page Guide
            </span>
            <h4 className="text-xs font-bold text-zinc-900">{pageTitle}</h4>
          </div>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          {onOpenFullGuide && (
            <button
              type="button"
              onClick={onOpenFullGuide}
              className="inline-flex items-center gap-1 text-[11px] font-bold text-blue-700 hover:text-blue-900 transition-colors cursor-pointer"
            >
              <span>Full Guide</span>
              <ArrowRight size={12} />
            </button>
          )}
          <button
            type="button"
            onClick={() => setIsExpanded((prev) => !prev)}
            className="p-1 text-zinc-400 hover:text-zinc-700 rounded-md transition-colors cursor-pointer"
            title={isExpanded ? 'Collapse instructions' : 'Expand instructions'}
          >
            {isExpanded ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
          </button>
        </div>
      </div>

      {isExpanded && (
        <div className="space-y-2 pt-1 border-t border-blue-100/80 text-xs">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            <div className="p-2.5 rounded-xl bg-white/90 border border-blue-100 space-y-1">
              <strong className="text-[11px] uppercase tracking-wide text-zinc-500 font-semibold block">
                What this page is for
              </strong>
              <p className="text-zinc-700 leading-relaxed text-[11px]">{purpose}</p>
            </div>

            <div className="p-2.5 rounded-xl bg-white/90 border border-blue-100 space-y-1">
              <strong className="text-[11px] uppercase tracking-wide text-blue-700 font-semibold block">
                What you need to do
              </strong>
              <p className="text-zinc-700 leading-relaxed text-[11px]">{actionRequired}</p>
            </div>
          </div>

          {tip && (
            <div className="p-2 rounded-lg bg-white/60 border border-blue-100 text-[11px] text-zinc-600 flex items-start gap-1.5">
              <Lightbulb size={13} className="text-amber-500 shrink-0 mt-0.5" />
              <span>{tip}</span>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
