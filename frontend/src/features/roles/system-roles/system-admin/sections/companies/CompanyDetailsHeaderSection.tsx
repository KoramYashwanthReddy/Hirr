import React from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowLeft, RefreshCw, Building2, Users, Briefcase, Send, Activity, Settings2, ShieldCheck,
} from 'lucide-react';
import { CompanyDetailData } from '../../types/system-admin.types';
import { CompanyModalTab } from '../../hooks/useCompanyDetail';

export interface CompanyDetailsHeaderSectionProps {
  company: CompanyDetailData | null;
  companyId: string | number;
  activeTab: CompanyModalTab;
  teamCount: number;
  jobsCount: number;
  applicationsCount: number;
  activityCount: number;
  isLoading: boolean;
  onTabChange: (tab: CompanyModalTab) => void;
  onRefresh: () => void;
}

export const CompanyDetailsHeaderSection: React.FC<CompanyDetailsHeaderSectionProps> = ({
  company,
  companyId,
  activeTab,
  teamCount,
  jobsCount,
  applicationsCount,
  activityCount,
  isLoading,
  onTabChange,
  onRefresh,
}) => {
  const navigate = useNavigate();
  const initials = (company?.name || 'Company')
    .split(' ')
    .map((n) => n[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  const isVerified = company?.verification === 'VERIFIED';

  return (
    <div className="space-y-4">
      {/* 1. Breadcrumb navigation */}
      <div className="flex items-center justify-between gap-3">
        <button
          type="button"
          onClick={() => navigate('/system-admin/companies')}
          className="inline-flex items-center gap-2 text-xs font-bold text-slate-600 hover:text-blue-600 transition-colors cursor-pointer bg-white px-3 py-1.5 rounded-xl border border-slate-200/90 shadow-2xs"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          <span>Back to Companies Directory</span>
        </button>

        <div className="text-[11px] font-mono text-slate-400">
          Tenant ID: <strong className="text-slate-700">#{companyId}</strong>
        </div>
      </div>

      {/* 2. Company Workspace Identity Banner */}
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-5 sm:p-6 bg-gradient-to-r from-slate-50/70 via-white to-blue-50/20">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-center gap-4 min-w-0">
            <div className="w-14 h-14 rounded-2xl bg-blue-600 text-white font-bold text-base flex items-center justify-center shrink-0 shadow-md shadow-blue-600/20">
              {initials}
            </div>
            <div className="min-w-0">
              <div className="flex flex-wrap items-center gap-2.5">
                <h1 className="font-display font-bold text-xl text-slate-900 truncate">
                  {company?.name || 'Enterprise Workspace'}
                </h1>
                <span className={`px-2.5 py-0.5 rounded text-xs font-bold border ${
                  isVerified
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : 'bg-amber-50 text-amber-700 border-amber-200'
                }`}>
                  {company?.verification || 'UNVERIFIED'}
                </span>
                <span className={`px-2.5 py-0.5 rounded text-xs font-bold border ${
                  company?.status === 'ACTIVE'
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : 'bg-rose-50 text-rose-700 border-rose-200'
                }`}>
                  {company?.status || 'ACTIVE'}
                </span>
              </div>
              <div className="text-xs text-slate-500 font-mono mt-1.5 flex flex-wrap items-center gap-2 truncate">
                <span>{company?.domain || company?.website || 'enterprise.hyrr.internal'}</span>
                <span>•</span>
                <span>Tier: <strong className="text-slate-800">{company?.companySize === '1000+' ? 'ENTERPRISE' : 'GROWTH'}</strong></span>
                {company?.industry && (
                  <>
                    <span>•</span>
                    <span className="font-sans text-slate-600">{company.industry}</span>
                  </>
                )}
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2 self-end sm:self-auto shrink-0">
            <button
              type="button"
              onClick={() => navigate(`/system-admin/verification/${companyId}`)}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold transition-colors cursor-pointer shadow-xs shadow-blue-600/20"
            >
              <ShieldCheck className="w-3.5 h-3.5" />
              <span>KYB Verification Case</span>
            </button>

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
            onClick={() => onTabChange('overview')}
            className={`py-2 px-3.5 rounded-xl transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'overview'
                ? 'bg-blue-600 text-white shadow-xs shadow-blue-600/20'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            <Building2 className="w-3.5 h-3.5" />
            <span>Overview &amp; Legal</span>
          </button>
          <button
            type="button"
            onClick={() => onTabChange('team')}
            className={`py-2 px-3.5 rounded-xl transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'team'
                ? 'bg-blue-600 text-white shadow-xs shadow-blue-600/20'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            <Users className="w-3.5 h-3.5" />
            <span>Team Members ({teamCount})</span>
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
            <span>Job Postings ({jobsCount})</span>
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
            onClick={() => onTabChange('governance')}
            className={`py-2 px-3.5 rounded-xl transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
              activeTab === 'governance'
                ? 'bg-blue-600 text-white shadow-xs shadow-blue-600/20'
                : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            <Settings2 className="w-3.5 h-3.5" />
            <span>Governance</span>
          </button>
        </div>
      </div>
    </div>
  );
};
