import React from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowLeft, RefreshCw, ShieldAlert, ShieldCheck, Activity,
  Building2, History, Scale, ExternalLink,
} from 'lucide-react';
import { CompanyVerificationItem } from '../../types/system-admin.types';
import { VerificationDetailTab } from '../../hooks/useVerificationDetail';

export interface VerificationCaseHeaderSectionProps {
  verification: CompanyVerificationItem | null;
  companyId: string | number;
  activeTab: VerificationDetailTab;
  eventsCount: number;
  isLoading: boolean;
  onTabChange: (tab: VerificationDetailTab) => void;
  onRefresh: () => void;
}

export const VerificationCaseHeaderSection: React.FC<VerificationCaseHeaderSectionProps> = ({
  verification,
  companyId,
  activeTab,
  eventsCount,
  isLoading,
  onTabChange,
  onRefresh,
}) => {
  const navigate = useNavigate();
  const initials = (verification?.companyName || 'Company')
    .split(' ')
    .map((n) => n[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  const isHighRisk = verification?.riskLevel === 'HIGH';
  const isMediumRisk = verification?.riskLevel === 'MEDIUM';

  const tabItems: Array<{ id: VerificationDetailTab; label: string; icon: React.ComponentType<{ className?: string }>; count?: number }> = [
    { id: 'stages', label: 'Approval Stages', icon: ShieldCheck, count: 6 },
    { id: 'signals', label: 'Automated Signals', icon: Activity },
    { id: 'profile', label: 'Corporate Profile', icon: Building2 },
    { id: 'history', label: 'Audit Events', icon: History, count: eventsCount },
    { id: 'decision', label: 'Compliance Adjudication', icon: Scale },
  ];

  return (
    <div className="space-y-4">
      {/* 1. Breadcrumb navigation */}
      <div className="flex items-center justify-between gap-3">
        <button
          type="button"
          onClick={() => navigate('/system-admin/verification')}
          className="inline-flex items-center gap-2 text-xs font-bold text-slate-600 hover:text-blue-600 transition-colors cursor-pointer bg-white px-3 py-1.5 rounded-xl border border-slate-200/90 shadow-2xs"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          <span>Back to Verification Queue</span>
        </button>

        <div className="text-[11px] font-mono text-slate-400">
          Case Record: <strong className="text-slate-700">KYB-CMP-{companyId}</strong>
        </div>
      </div>

      {/* 2. Main case identity header */}
      <div className="bg-white rounded-3xl border border-slate-200/90 shadow-2xs p-6">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-6 pb-6 border-b border-slate-100">
          <div className="flex items-start gap-4">
            <div className="w-14 h-14 rounded-2xl bg-gradient-to-br from-blue-600 to-indigo-700 text-white font-bold font-display text-xl flex items-center justify-center shadow-md shadow-blue-500/20 shrink-0">
              {initials}
            </div>
            <div>
              <div className="flex items-center gap-2.5 flex-wrap">
                <h1 className="text-xl font-bold font-display text-slate-900 tracking-tight">
                  {verification?.companyName || 'Loading verification case...'}
                </h1>

                {/* Risk Level Pill */}
                <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider ${
                  isHighRisk
                    ? 'bg-rose-50 text-rose-700 border border-rose-200/60'
                    : isMediumRisk
                    ? 'bg-amber-50 text-amber-700 border border-amber-200/60'
                    : 'bg-emerald-50 text-emerald-700 border border-emerald-200/60'
                }`}>
                  {isHighRisk ? <ShieldAlert className="w-3 h-3 text-rose-500" /> : <ShieldCheck className="w-3 h-3 text-emerald-500" />}
                  {verification?.riskLevel || 'UNKNOWN'} RISK ({verification?.riskScore ?? 0}/100)
                </span>

                {/* Status Pill */}
                <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider bg-slate-100 text-slate-700 border border-slate-200">
                  {verification?.status || 'PENDING'}
                </span>
              </div>

              <div className="flex items-center gap-3 text-xs text-slate-500 mt-1.5 flex-wrap">
                {verification?.website && (
                  <a
                    href={verification.website.startsWith('http') ? verification.website : `https://${verification.website}`}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-flex items-center gap-1 font-mono text-blue-600 hover:underline"
                  >
                    <span>{verification.website}</span>
                    <ExternalLink className="w-3 h-3" />
                  </a>
                )}
                <span>&bull;</span>
                <span>Submitted by: <strong className="text-slate-700">{verification?.ownerName || 'Unknown Owner'}</strong></span>
                {verification?.ownerEmail && (
                  <>
                    <span>&bull;</span>
                    <span className="font-mono text-slate-600">{verification.ownerEmail}</span>
                  </>
                )}
              </div>
            </div>
          </div>

          <div className="flex items-center gap-3 self-end md:self-center">
            <button
              type="button"
              onClick={onRefresh}
              disabled={isLoading}
              className="inline-flex items-center gap-2 px-3.5 py-2 rounded-xl bg-slate-100 hover:bg-slate-200 active:bg-slate-300 text-slate-700 text-xs font-bold transition-all cursor-pointer disabled:opacity-50"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
              <span>Refresh Case</span>
            </button>
          </div>
        </div>

        {/* 3. Sub-tabs bar */}
        <div className="flex items-center gap-2 pt-4 overflow-x-auto">
          {tabItems.map((tab) => {
            const Icon = tab.icon;
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                onClick={() => onTabChange(tab.id)}
                className={`inline-flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition-all cursor-pointer shrink-0 ${
                  isActive
                    ? 'bg-blue-600 text-white shadow-sm shadow-blue-500/20'
                    : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100'
                }`}
              >
                <Icon className="w-3.5 h-3.5" />
                <span>{tab.label}</span>
                {tab.count !== undefined && (
                  <span className={`px-1.5 py-0.5 rounded-full text-[10px] font-mono ${
                    isActive ? 'bg-white/20 text-white' : 'bg-slate-200 text-slate-700'
                  }`}>
                    {tab.count}
                  </span>
                )}
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
};
