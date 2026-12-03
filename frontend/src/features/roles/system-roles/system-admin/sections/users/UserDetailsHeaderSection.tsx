import React from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowLeft, RefreshCw, User, Briefcase, Send, Activity, Settings2,
} from 'lucide-react';
import { UserDetailData } from '../../types/system-admin.types';

export interface UserDetailsHeaderSectionProps {
  detail: UserDetailData | null;
  userId: string | number;
  activeTab: 'profile' | 'jobs' | 'applications' | 'activity' | 'admin';
  jobsCount: number;
  applicationsCount: number;
  activityCount: number;
  isLoading: boolean;
  basePath?: string;
  onTabChange: (tab: 'profile' | 'jobs' | 'applications' | 'activity' | 'admin') => void;
  onRefresh: () => void;
}

export const UserDetailsHeaderSection: React.FC<UserDetailsHeaderSectionProps> = ({
  detail,
  userId,
  activeTab,
  jobsCount,
  applicationsCount,
  activityCount,
  isLoading,
  basePath = '/system-admin/users',
  onTabChange,
  onRefresh,
}) => {
  const navigate = useNavigate();
  const initials = (detail?.name || 'User')
    .split(' ')
    .map((n) => n[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  return (
    <div className="space-y-4">
      {/* 1. Breadcrumb navigation */}
      <div className="flex items-center justify-between gap-3">
        <button
          type="button"
          onClick={() => navigate(basePath)}
          className="inline-flex items-center gap-2 text-xs font-bold text-slate-600 hover:text-blue-600 transition-colors cursor-pointer bg-white px-3 py-1.5 rounded-xl border border-slate-200/90 shadow-2xs"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          <span>Back to Users Directory</span>
        </button>

        <div className="text-[11px] font-mono text-slate-400">
          User ID: <strong className="text-slate-700">#{userId}</strong>
        </div>
      </div>

      {/* 2. User Identity Banner */}
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-5 sm:p-6 bg-gradient-to-r from-slate-50/70 via-white to-blue-50/20">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-center gap-4 min-w-0">
            <div className="w-14 h-14 rounded-2xl bg-blue-600 text-white font-bold text-base flex items-center justify-center shrink-0 shadow-md shadow-blue-600/20">
              {initials}
            </div>
            <div className="min-w-0">
              <div className="flex flex-wrap items-center gap-2.5">
                <h1 className="font-display font-bold text-xl text-slate-900 truncate">
                  {detail?.name || 'Platform User'}
                </h1>
                <span className="text-xs font-mono font-bold text-blue-600 bg-blue-50 px-2.5 py-0.5 rounded-full border border-blue-200">
                  {detail?.userCode || `USR${String(userId).padStart(3, '0')}`}
                </span>
                <span className={`px-2.5 py-0.5 rounded text-xs font-bold border ${
                  detail?.active
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : 'bg-rose-50 text-rose-700 border-rose-200'
                }`}>
                  {detail?.active ? 'Active' : 'Suspended'}
                </span>
              </div>
              <div className="text-xs text-slate-500 font-mono mt-1.5 flex flex-wrap items-center gap-2 truncate">
                <span>{detail?.email}</span>
                <span>•</span>
                <span>Role: <strong className="text-slate-800">{detail?.role || 'USER'}</strong></span>
                {detail?.company && (
                  <>
                    <span>•</span>
                    <span className="font-sans text-slate-600">{detail.company}</span>
                  </>
                )}
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2 self-end sm:self-auto shrink-0">
            <button
              type="button"
              onClick={onRefresh}
              disabled={isLoading}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-bold text-slate-700 transition-colors cursor-pointer shadow-2xs"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
              <span>Refresh</span>
            </button>
          </div>
        </div>

        {/* 3. Subtabs Bar */}
        <div className="mt-5 pt-3 border-t border-slate-100 flex items-center gap-1 overflow-x-auto text-xs font-bold select-none">
          <button
            type="button"
            onClick={() => onTabChange('profile')}
            className={`py-2 px-3.5 rounded-xl transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'profile'
                ? 'bg-blue-600 text-white shadow-xs shadow-blue-600/20'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            <User className="w-3.5 h-3.5" />
            <span>Profile &amp; Identity</span>
          </button>
          <button
            type="button"
            onClick={() => onTabChange('jobs')}
            className={`py-2 px-3.5 rounded-xl transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'jobs'
                ? 'bg-blue-600 text-white shadow-xs shadow-blue-600/20'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            <Briefcase className="w-3.5 h-3.5" />
            <span>Jobs &amp; Postings ({jobsCount})</span>
          </button>
          <button
            type="button"
            onClick={() => onTabChange('applications')}
            className={`py-2 px-3.5 rounded-xl transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'applications'
                ? 'bg-blue-600 text-white shadow-xs shadow-blue-600/20'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            <Send className="w-3.5 h-3.5" />
            <span>Applications ({applicationsCount})</span>
          </button>
          <button
            type="button"
            onClick={() => onTabChange('activity')}
            className={`py-2 px-3.5 rounded-xl transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'activity'
                ? 'bg-blue-600 text-white shadow-xs shadow-blue-600/20'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            <Activity className="w-3.5 h-3.5" />
            <span>Audit &amp; Activity ({activityCount})</span>
          </button>
          <button
            type="button"
            onClick={() => onTabChange('admin')}
            className={`py-2 px-3.5 rounded-xl transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'admin'
                ? 'bg-blue-600 text-white shadow-xs shadow-blue-600/20'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            <Settings2 className="w-3.5 h-3.5" />
            <span>Admin Controls</span>
          </button>
        </div>
      </div>
    </div>
  );
};
