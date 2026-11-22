import React, { useEffect } from 'react';
import {
  X, RefreshCw, Building2, Users, Briefcase, Send, Activity, Settings2,
} from 'lucide-react';
import { useCompanyDetail, CompanyModalTab } from '../../../hooks/useCompanyDetail';
import { CompanyDetailOverviewTab } from './CompanyDetailOverviewTab';
import { CompanyDetailTeamTab } from './CompanyDetailTeamTab';
import { CompanyDetailJobsTab } from './CompanyDetailJobsTab';
import { CompanyDetailApplicationsTab } from './CompanyDetailApplicationsTab';
import { CompanyDetailActivityTab } from './CompanyDetailActivityTab';
import { CompanyDetailGovernanceTab } from './CompanyDetailGovernanceTab';

export interface SystemAdminCompanyDetailsModalProps {
  companyId: number | string | null;
  onClose: () => void;
}

export const SystemAdminCompanyDetailsModal: React.FC<SystemAdminCompanyDetailsModalProps> = ({
  companyId,
  onClose,
}) => {
  const {
    company,
    team,
    jobs,
    applications,
    activity,
    activeTab,
    isLoading,
    isUpdating,
    setActiveTab,
    updateStatus,
    toggleVerification,
    refresh,
  } = useCompanyDetail(companyId);

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    if (companyId) {
      window.addEventListener('keydown', handleKeyDown);
      document.body.style.overflow = 'hidden';
    }
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
      document.body.style.overflow = '';
    };
  }, [companyId, onClose]);

  if (!companyId) return null;

  const initials = (company?.name || 'Company')
    .split(' ')
    .map((n) => n[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  const isVerified = company?.verification === 'VERIFIED';

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-6 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
      <div
        className="relative w-full max-w-3xl bg-white rounded-3xl shadow-2xl border border-slate-200 flex flex-col max-h-[90vh] overflow-hidden animate-in zoom-in-95 duration-200"
        role="dialog"
        aria-modal="true"
        aria-label="Company Details Inspection Console"
      >
        {/* 1. Modal Top Banner Header */}
        <div className="p-5 sm:p-6 border-b border-slate-100 flex items-start justify-between gap-4 bg-gradient-to-r from-slate-50 via-white to-blue-50/30">
          <div className="flex items-start gap-3.5 min-w-0">
            <div className="w-12 h-12 rounded-2xl bg-blue-600 text-white font-bold text-sm flex items-center justify-center shrink-0 shadow-md shadow-blue-600/20">
              {initials}
            </div>
            <div className="min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <h2 className="font-display font-bold text-lg text-slate-900 truncate">
                  {company?.name || 'Enterprise Workspace'}
                </h2>
                <span className={`px-2 py-0.5 rounded text-[11px] font-bold border ${
                  isVerified
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : 'bg-amber-50 text-amber-700 border-amber-200'
                }`}>
                  {company?.verification || 'UNVERIFIED'}
                </span>
                <span className={`px-2 py-0.5 rounded text-[11px] font-bold border ${
                  company?.status === 'ACTIVE'
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : 'bg-rose-50 text-rose-700 border-rose-200'
                }`}>
                  {company?.status || 'ACTIVE'}
                </span>
              </div>
              <div className="text-xs text-slate-500 font-mono mt-1 truncate">
                {company?.domain || company?.website || 'enterprise.hyrr.internal'} • Tier:{' '}
                <span className="font-bold text-slate-800">{company?.companySize === '1000+' ? 'ENTERPRISE' : 'GROWTH'}</span>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={refresh}
              disabled={isLoading}
              className="p-2 rounded-xl border border-slate-200 text-slate-500 hover:text-slate-800 hover:bg-slate-50 transition-colors cursor-pointer"
              title="Refresh Company Data"
            >
              <RefreshCw className={`w-4 h-4 ${isLoading ? 'animate-spin' : ''}`} />
            </button>
            <button
              type="button"
              onClick={onClose}
              className="p-2 rounded-xl border border-slate-200 text-slate-500 hover:text-slate-800 hover:bg-slate-50 transition-colors cursor-pointer"
              title="Close (Esc)"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        </div>

        {/* 2. Modal Subtabs Navigation */}
        <div className="flex items-center gap-1 px-5 border-b border-slate-100 bg-slate-50/50 overflow-x-auto text-xs font-bold select-none">
          <button
            type="button"
            onClick={() => setActiveTab('overview')}
            className={`py-3 px-3.5 border-b-2 transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'overview'
                ? 'border-blue-600 text-blue-600 bg-white/80'
                : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Building2 className="w-3.5 h-3.5" />
            <span>Overview & Legal</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('team')}
            className={`py-3 px-3.5 border-b-2 transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'team'
                ? 'border-blue-600 text-blue-600 bg-white/80'
                : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Users className="w-3.5 h-3.5" />
            <span>Team Members ({team.length})</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('jobs')}
            className={`py-3 px-3.5 border-b-2 transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'jobs'
                ? 'border-blue-600 text-blue-600 bg-white/80'
                : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Briefcase className="w-3.5 h-3.5" />
            <span>Job Postings ({jobs.length})</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('applications')}
            className={`py-3 px-3.5 border-b-2 transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'applications'
                ? 'border-blue-600 text-blue-600 bg-white/80'
                : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Send className="w-3.5 h-3.5" />
            <span>Applications ({applications.length})</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('activity')}
            className={`py-3 px-3.5 border-b-2 transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'activity'
                ? 'border-blue-600 text-blue-600 bg-white/80'
                : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Activity className="w-3.5 h-3.5" />
            <span>Audit & Activity ({activity.length})</span>
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('governance')}
            className={`py-3 px-3.5 border-b-2 transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'governance'
                ? 'border-blue-600 text-blue-600 bg-white/80'
                : 'border-transparent text-slate-500 hover:text-slate-800'
            }`}
          >
            <Settings2 className="w-3.5 h-3.5" />
            <span>Governance</span>
          </button>
        </div>

        {/* 3. Modal Content Scrollable Area */}
        <div className="p-5 sm:p-6 overflow-y-auto flex-1 min-h-[300px]">
          {isLoading && !company ? (
            <div className="py-16 text-center text-xs font-semibold text-slate-400 flex flex-col items-center gap-2">
              <div className="w-6 h-6 border-2 border-blue-600 border-t-transparent rounded-full animate-spin" />
              <span>Fetching complete company workspace profile...</span>
            </div>
          ) : company ? (
            <>
              {activeTab === 'overview' && <CompanyDetailOverviewTab company={company} />}
              {activeTab === 'team' && <CompanyDetailTeamTab team={team} />}
              {activeTab === 'jobs' && <CompanyDetailJobsTab jobs={jobs} />}
              {activeTab === 'applications' && <CompanyDetailApplicationsTab applications={applications} />}
              {activeTab === 'activity' && <CompanyDetailActivityTab activity={activity} />}
              {activeTab === 'governance' && (
                <CompanyDetailGovernanceTab
                  company={company}
                  isUpdating={isUpdating}
                  onUpdateStatus={updateStatus}
                  onToggleVerification={toggleVerification}
                />
              )}
            </>
          ) : (
            <div className="py-16 text-center text-xs text-rose-500">
              Failed to load company profile from platform API.
            </div>
          )}
        </div>

        {/* 4. Modal Sticky Bottom Footer */}
        <div className="p-4 border-t border-slate-100 bg-slate-50 flex items-center justify-between text-xs text-slate-500">
          <span className="font-mono text-[11px]">Company ID: #{companyId} • HirrApp Multi-Tenant Governance</span>
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-1.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 font-bold text-slate-700 transition-colors cursor-pointer"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};
