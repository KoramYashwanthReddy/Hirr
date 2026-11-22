import React from 'react';
import { Briefcase, CheckCircle2, Clock, PauseCircle, Users, Eye } from 'lucide-react';
import { SystemAdminJobStats } from '../../types/system-admin.types';

export interface JobStatsSectionProps {
  stats: SystemAdminJobStats | null;
  isLoading: boolean;
}

export const JobStatsSection: React.FC<JobStatsSectionProps> = ({ stats, isLoading }) => {
  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      {/* 1. Total Job Postings */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
        <div>
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Total Requisitions</div>
          <div className="mt-1 font-display font-bold text-2xl text-slate-900">
            {isLoading ? '...' : (stats?.totalJobs ?? 0)}
          </div>
          <div className="text-[11px] text-slate-500 font-medium mt-0.5">platform-wide job postings</div>
        </div>
        <div className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0 border border-blue-200">
          <Briefcase className="w-5 h-5" />
        </div>
      </div>

      {/* 2. Active Listings */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
        <div>
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Active Listings</div>
          <div className="mt-1 font-display font-bold text-2xl text-emerald-600">
            {isLoading ? '...' : (stats?.activeJobs ?? 0)}
          </div>
          <div className="text-[11px] text-slate-500 font-medium mt-0.5">live on talent marketplace</div>
        </div>
        <div className="w-10 h-10 rounded-xl bg-emerald-50 text-emerald-600 flex items-center justify-center shrink-0 border border-emerald-200">
          <CheckCircle2 className="w-5 h-5" />
        </div>
      </div>

      {/* 3. Pending / Drafts */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
        <div>
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Drafts &amp; In-Review</div>
          <div className="mt-1 font-display font-bold text-2xl text-amber-600">
            {isLoading ? '...' : ((stats?.draftJobs ?? 0) + (stats?.pendingApprovalJobs ?? 0))}
          </div>
          <div className="text-[11px] text-slate-500 font-medium mt-0.5">awaiting publication</div>
        </div>
        <div className="w-10 h-10 rounded-xl bg-amber-50 text-amber-600 flex items-center justify-center shrink-0 border border-amber-200">
          <Clock className="w-5 h-5" />
        </div>
      </div>

      {/* 4. Closed / Paused */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
        <div>
          <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Paused &amp; Closed</div>
          <div className="mt-1 font-display font-bold text-2xl text-slate-700">
            {isLoading ? '...' : ((stats?.pausedJobs ?? 0) + (stats?.closedJobs ?? 0))}
          </div>
          <div className="text-[11px] text-slate-500 font-medium mt-0.5">filled or archived positions</div>
        </div>
        <div className="w-10 h-10 rounded-xl bg-slate-50 text-slate-600 flex items-center justify-center shrink-0 border border-slate-200">
          <PauseCircle className="w-5 h-5" />
        </div>
      </div>
    </div>
  );
};
