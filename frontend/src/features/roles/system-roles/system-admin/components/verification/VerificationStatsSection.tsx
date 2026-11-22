import React from 'react';
import { ShieldCheck, Clock, ShieldAlert, Filter } from 'lucide-react';

export interface VerificationStatsSectionProps {
  totalCount: number;
  pendingCount: number;
  highRiskCount: number;
  filteredCount: number;
  isLoading: boolean;
}

export const VerificationStatsSection: React.FC<VerificationStatsSectionProps> = ({
  totalCount,
  pendingCount,
  highRiskCount,
  filteredCount,
  isLoading,
}) => {
  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      {/* 1. Total Submissions */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
        <div>
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Queue Total</div>
          <div className="mt-1 font-display font-bold text-2xl text-slate-900">
            {isLoading ? '...' : totalCount}
          </div>
          <div className="text-[11px] text-slate-500 font-medium mt-0.5">submitted applications</div>
        </div>
        <div className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0 border border-blue-200">
          <ShieldCheck className="w-5 h-5" />
        </div>
      </div>

      {/* 2. Pending Reviews */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
        <div>
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Pending Review</div>
          <div className="mt-1 font-display font-bold text-2xl text-amber-600">
            {isLoading ? '...' : pendingCount}
          </div>
          <div className="text-[11px] text-slate-500 font-medium mt-0.5">awaiting compliance officer</div>
        </div>
        <div className="w-10 h-10 rounded-xl bg-amber-50 text-amber-600 flex items-center justify-center shrink-0 border border-amber-200">
          <Clock className="w-5 h-5" />
        </div>
      </div>

      {/* 3. High Risk */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
        <div>
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">High Risk Alert</div>
          <div className="mt-1 font-display font-bold text-2xl text-rose-600">
            {isLoading ? '...' : highRiskCount}
          </div>
          <div className="text-[11px] text-slate-500 font-medium mt-0.5">anomalous signals flagged</div>
        </div>
        <div className="w-10 h-10 rounded-xl bg-rose-50 text-rose-600 flex items-center justify-center shrink-0 border border-rose-200">
          <ShieldAlert className="w-5 h-5" />
        </div>
      </div>

      {/* 4. Filtered Count */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
        <div>
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Filtered View</div>
          <div className="mt-1 font-display font-bold text-2xl text-slate-700">
            {isLoading ? '...' : filteredCount}
          </div>
          <div className="text-[11px] text-slate-500 font-medium mt-0.5">cases matched</div>
        </div>
        <div className="w-10 h-10 rounded-xl bg-slate-50 text-slate-600 flex items-center justify-center shrink-0 border border-slate-200">
          <Filter className="w-5 h-5" />
        </div>
      </div>
    </div>
  );
};
