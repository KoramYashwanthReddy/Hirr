import React from 'react';
import {
  Users, Briefcase, Shield, Video, Target, Star,
  Zap, BarChart3, Puzzle, Layers, CheckCircle2,
} from 'lucide-react';
import { PlanSeatAllocation, PlanFeatureEntitlement } from '../../types/license.types';

export const ROLE_ICONS: Record<string, React.ReactNode> = {
  RECRUITER: <Briefcase className="w-4 h-4" />,
  HR_MANAGER: <Users className="w-4 h-4" />,
  COMPANY_ADMIN: <Shield className="w-4 h-4" />,
  INTERVIEWER: <Video className="w-4 h-4" />,
  HIRING_MANAGER: <Target className="w-4 h-4" />,
};

export const CATEGORY_ICONS: Record<string, React.ReactNode> = {
  'AI & Automation': <Zap className="w-3 h-3" />,
  Integrations: <Puzzle className="w-3 h-3" />,
  Analytics: <BarChart3 className="w-3 h-3" />,
  'Interview Tools': <Video className="w-3 h-3" />,
  Platform: <Layers className="w-3 h-3" />,
};

export function SeatCard({ seat }: { seat: PlanSeatAllocation }) {
  const icon = ROLE_ICONS[seat.roleType] ?? <Users className="w-4 h-4" />;
  const unlimited = seat.seatsAllocated === -1;
  const usagePct = unlimited ? 0 : seat.seatsAllocated > 0 ? Math.round((seat.seatsUsed / seat.seatsAllocated) * 100) : 0;

  return (
    <div className="bg-white border border-zinc-200 rounded-xl p-3.5 space-y-2.5 shadow-2xs">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <div className="w-7 h-7 rounded-lg bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center shrink-0">
            {icon}
          </div>
          <span className="text-xs font-bold text-zinc-900">{seat.roleDisplayName}</span>
        </div>
        <span className="text-[11px] font-mono font-bold text-zinc-700">
          {seat.seatsUsed} / {unlimited ? '∞' : seat.seatsAllocated}
        </span>
      </div>
      <p className="text-[11px] text-zinc-500 leading-relaxed">{seat.description}</p>
      {!unlimited && seat.seatsAllocated > 0 && (
        <div className="space-y-1">
          <div className="h-1.5 w-full bg-zinc-100 rounded-full overflow-hidden">
            <div
              className={`h-1.5 rounded-full transition-all duration-500 ${usagePct >= 90 ? 'bg-rose-500' : usagePct >= 70 ? 'bg-amber-500' : 'bg-blue-500'}`}
              style={{ width: `${usagePct}%` }}
            />
          </div>
          <span className="text-[10px] text-zinc-400">{seat.seatsAllocated - seat.seatsUsed} seats available</span>
        </div>
      )}
      {unlimited && (
        <span className="inline-flex items-center gap-1 text-[10px] font-semibold text-emerald-700 bg-emerald-50 border border-emerald-200 rounded-md px-1.5 py-0.5">
          <Star className="w-2.5 h-2.5" /> Unlimited Seats
        </span>
      )}
    </div>
  );
}

export function FeatureGrid({ features }: { features: PlanFeatureEntitlement[] }) {
  const enabled = features.filter((f) => f.enabled);
  const byCategory = enabled.reduce<Record<string, PlanFeatureEntitlement[]>>((acc, f) => {
    const cat = f.category || 'Platform';
    if (!acc[cat]) acc[cat] = [];
    acc[cat].push(f);
    return acc;
  }, {});

  return (
    <div className="space-y-3">
      {Object.entries(byCategory).map(([cat, items]) => (
        <div key={cat}>
          <div className="flex items-center gap-1.5 mb-2">
            <span className="text-zinc-500">{CATEGORY_ICONS[cat] ?? <Layers className="w-3 h-3" />}</span>
            <span className="text-[10px] font-mono font-bold text-zinc-500 uppercase tracking-wider">{cat}</span>
          </div>
          <div className="grid grid-cols-2 gap-1.5">
            {items.map((f) => (
              <div key={f.featureKey} className="flex items-center gap-1.5 text-[11px] text-zinc-700">
                <CheckCircle2 className="w-3 h-3 text-emerald-600 shrink-0" />
                <span>{f.featureName}</span>
              </div>
            ))}
          </div>
        </div>
      ))}
    </div>
  );
}
