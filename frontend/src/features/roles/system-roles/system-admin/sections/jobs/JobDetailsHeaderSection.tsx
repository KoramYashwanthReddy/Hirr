import React from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowLeft,
  Briefcase,
  Building2,
  MapPin,
  RefreshCw,
  Users,
  ShieldCheck,
  Activity,
} from 'lucide-react';
import { SystemAdminJobItem } from '../../types/system-admin.types';
import { JobDetailTab } from '../../hooks/useJobDetail';

export interface JobDetailsHeaderSectionProps {
  job: SystemAdminJobItem | null;
  jobId: string | number;
  activeTab: JobDetailTab;
  applicationsCount: number;
  activityCount?: number;
  isLoading: boolean;
  basePath?: string;
  onTabChange: (tab: JobDetailTab) => void;
  onRefresh: () => void;
}

export const JobDetailsHeaderSection: React.FC<JobDetailsHeaderSectionProps> = ({
  job,
  jobId,
  activeTab,
  applicationsCount,
  activityCount,
  isLoading,
  basePath = '/system-admin/jobs',
  onTabChange,
  onRefresh,
}) => {
  const tabs: { id: JobDetailTab; label: string; icon: React.ComponentType<{ className?: string }>; count?: number }[] = [
    { id: 'overview', label: 'Overview & Specs', icon: Briefcase },
    { id: 'applications', label: 'Applications Received', icon: Users, count: applicationsCount },
    { id: 'activity', label: 'Audit & Activity', icon: Activity, count: activityCount },
    { id: 'governance', label: 'Governance & Lifecycle', icon: ShieldCheck },
  ];

  const isActive = job?.status === 'ACTIVE' || job?.status === 'PUBLISHED';
  const isPaused = job?.status === 'PAUSED';

  return (
    <div className="space-y-4 pb-2 border-b border-slate-100">
      {/* 1. Back button & Actions bar */}
      <div className="flex items-center justify-between gap-3">
        <Link
          to={basePath}
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-blue-600 transition-colors"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          <span>Back to Job Postings Directory</span>
        </Link>

        <button
          type="button"
          onClick={onRefresh}
          disabled={isLoading}
          className="inline-flex items-center gap-2 px-3 py-1.5 rounded-xl border border-slate-200/90 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 shadow-2xs transition-colors cursor-pointer disabled:opacity-50"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
          <span>Refresh Requisition</span>
        </button>
      </div>

      {/* 2. Title & Identity Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-start gap-3.5">
          <div className="w-12 h-12 rounded-2xl bg-blue-600 text-white flex items-center justify-center font-display font-bold shadow-md shadow-blue-500/20 shrink-0">
            <Briefcase className="w-6 h-6" />
          </div>
          <div>
            <div className="flex items-center gap-2.5 flex-wrap">
              <h1 className="font-display font-bold text-xl sm:text-2xl text-slate-900 tracking-tight">
                {job?.title || `Job Requisition #${jobId}`}
              </h1>
              {job && (
                <span
                  className={`px-2.5 py-0.5 rounded-full text-xs font-semibold ${
                    isActive
                      ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                      : isPaused
                      ? 'bg-amber-50 text-amber-700 border border-amber-200'
                      : 'bg-slate-100 text-slate-700 border border-slate-200'
                  }`}
                >
                  {job.status}
                </span>
              )}
            </div>

            <div className="flex items-center gap-3 text-xs text-slate-500 mt-1 flex-wrap">
              {job?.company && (
                <>
                  <span className="font-semibold text-slate-800 flex items-center gap-1">
                    <Building2 className="w-3.5 h-3.5 text-blue-500" />
                    {job.company}
                  </span>
                  <span>•</span>
                </>
              )}
              {job?.location && (
                <>
                  <span className="flex items-center gap-1">
                    <MapPin className="w-3.5 h-3.5 text-slate-400" />
                    {job.location}
                  </span>
                  <span>•</span>
                </>
              )}
              <span className="font-mono text-slate-400">REQ-#{jobId}</span>
            </div>
          </div>
        </div>
      </div>

      {/* 3. Navigation Tabs */}
      <div className="flex items-center gap-2 overflow-x-auto pt-2 scrollbar-none">
        {tabs.map((tab) => {
          const Icon = tab.icon;
          const isCurrent = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => onTabChange(tab.id)}
              className={`inline-flex items-center gap-2 px-3.5 py-2 rounded-xl text-xs font-semibold transition-all cursor-pointer whitespace-nowrap ${
                isCurrent
                  ? 'bg-blue-600 text-white shadow-xs shadow-blue-600/30'
                  : 'bg-white text-slate-600 border border-slate-200/90 hover:bg-slate-50'
              }`}
            >
              <Icon className="w-3.5 h-3.5" />
              <span>{tab.label}</span>
              {typeof tab.count === 'number' && (
                <span
                  className={`ml-1 px-1.5 py-0.2 rounded-full text-[10px] font-mono ${
                    isCurrent ? 'bg-blue-700 text-white' : 'bg-slate-100 text-slate-600'
                  }`}
                >
                  {tab.count}
                </span>
              )}
            </button>
          );
        })}
      </div>
    </div>
  );
};
