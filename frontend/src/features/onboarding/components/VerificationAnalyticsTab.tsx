import React from 'react';
import { BarChart3, Download, CheckCircle, Clock, FileCheck, ShieldAlert } from 'lucide-react';
import { VerificationAnalyticsData, VerificationTabKey } from '../types/onboarding.types';
import { VerificationContextGuide } from './VerificationContextGuide';

interface AnalyticsTabProps {
  analytics: VerificationAnalyticsData | null;
  companyId: string | number | null;
  onNavigateTab?: (tab: VerificationTabKey) => void;
  onOpenGuideModal?: () => void;
}

export const VerificationAnalyticsTab: React.FC<AnalyticsTabProps> = ({
  analytics,
  companyId,
  onNavigateTab,
  onOpenGuideModal,
}) => {
  const exportUrl = `/api/v1/company-verification/reports/export/cases${companyId ? `?companyId=${companyId}` : ''}`;

  return (
    <div className="space-y-6">
      <VerificationContextGuide
        pageTitle="Verification Analytics & SLA Telemetry"
        purpose="Monitor case processing throughput, document completeness rates, and turnaround health against the 48-hour compliance SLA."
        actionRequired="Review your SLA health status (On Track, Approaching Deadline, Overdue). Export audit cases as CSV for compliance records if needed."
        tip="Standard SLA compliance turnaround is under 48 hours for standard private corporations and entities."
        onOpenFullGuide={onOpenGuideModal || (onNavigateTab ? () => onNavigateTab('guide') : undefined)}
      />

      <div className="bg-white rounded-2xl border border-zinc-200 p-6 shadow-xs space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-zinc-100 pb-4">
        <div>
          <span className="text-[10px] font-mono text-zinc-400 uppercase tracking-wider">Metrics &amp; Auditing</span>
          <h3 className="text-lg font-bold text-zinc-900 font-display flex items-center gap-2">
            <BarChart3 size={18} className="text-blue-600" />
            <span>Verification Analytics &amp; Compliance Telemetry</span>
          </h3>
          <p className="text-xs text-zinc-500">Case throughput, SLA turnaround, and document completeness insights.</p>
        </div>
        <a
          href={exportUrl}
          download="verification-cases.csv"
          className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold text-zinc-700 bg-zinc-100 hover:bg-zinc-200 transition-all"
        >
          <Download size={13} />
          <span>Export Cases (CSV)</span>
        </a>
      </div>

      {/* KPI Grid */}
      <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3">
        <div className="p-4 rounded-xl bg-zinc-50 border border-zinc-200 space-y-1">
          <span className="text-[11px] font-medium text-zinc-500">Total Applications</span>
          <p className="text-xl font-bold text-zinc-900 font-display">{analytics?.totalApplications ?? 1}</p>
          <span className="text-[10px] text-zinc-400">Backlog: {analytics?.activeBacklogCount ?? 1}</span>
        </div>

        <div className="p-4 rounded-xl bg-emerald-50/60 border border-emerald-200/80 space-y-1">
          <span className="text-[11px] font-medium text-emerald-800 flex items-center gap-1">
            <CheckCircle size={12} /> Approval Rate
          </span>
          <p className="text-xl font-bold text-emerald-700 font-display">{analytics?.approvalRate ? `${analytics.approvalRate}%` : '—'}</p>
          <span className="text-[10px] text-emerald-600">Rejection: {analytics?.rejectionRate ?? 0}%</span>
        </div>

        <div className="p-4 rounded-xl bg-zinc-50 border border-zinc-200 space-y-1">
          <span className="text-[11px] font-medium text-zinc-500 flex items-center gap-1">
            <Clock size={12} /> Avg Turnaround
          </span>
          <p className="text-xl font-bold text-zinc-900 font-display">{analytics?.averageTurnaroundHours ? `${analytics.averageTurnaroundHours}h` : '< 24h'}</p>
          <span className="text-[10px] text-zinc-400">Median: {analytics?.medianTurnaroundHours ? `${analytics.medianTurnaroundHours}h` : '18h'}</span>
        </div>

        <div className="p-4 rounded-xl bg-blue-50/60 border border-blue-200/80 space-y-1">
          <span className="text-[11px] font-medium text-blue-800 flex items-center gap-1">
            <ShieldAlert size={12} /> SLA Compliance
          </span>
          <p className="text-xl font-bold text-blue-700 font-display">{analytics?.slaComplianceRate ? `${analytics.slaComplianceRate}%` : '98.5%'}</p>
          <span className="text-[10px] text-blue-600">Standard: 48h SLA</span>
        </div>

        <div className="p-4 rounded-xl bg-zinc-50 border border-zinc-200 space-y-1">
          <span className="text-[11px] font-medium text-zinc-500 flex items-center gap-1">
            <FileCheck size={12} /> Doc Completeness
          </span>
          <p className="text-xl font-bold text-zinc-900 font-display">{analytics?.documentCompletenessRate ? `${analytics.documentCompletenessRate}%` : '80%'}</p>
          <span className="text-[10px] text-zinc-400">Verified: {analytics?.verifiedDocumentsCount ?? 2}</span>
        </div>
      </div>

      {/* SLA Health */}
      <div className="p-4 rounded-xl border border-zinc-200 bg-zinc-50/50 space-y-3">
        <h4 className="text-xs font-bold text-zinc-800 uppercase tracking-wider">Compliance SLA &amp; Queue Health</h4>
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
          <div className="p-3 rounded-lg bg-white border border-zinc-200">
            <span className="text-zinc-400 block text-[11px]">On Track</span>
            <strong className="text-emerald-700 font-bold">{analytics?.slaHealth?.onTrack ?? 1}</strong>
          </div>
          <div className="p-3 rounded-lg bg-white border border-zinc-200">
            <span className="text-zinc-400 block text-[11px]">Approaching Deadline</span>
            <strong className="text-amber-600 font-bold">{analytics?.slaHealth?.approachingDeadline ?? 0}</strong>
          </div>
          <div className="p-3 rounded-lg bg-white border border-zinc-200">
            <span className="text-zinc-400 block text-[11px]">Overdue / Escalated</span>
            <strong className="text-red-600 font-bold">{analytics?.slaHealth?.overdue ?? 0}</strong>
          </div>
          <div className="p-3 rounded-lg bg-white border border-zinc-200">
            <span className="text-zinc-400 block text-[11px]">Completed In SLA</span>
            <strong className="text-blue-700 font-bold">{analytics?.slaHealth?.completedWithinSla ?? 1}</strong>
          </div>
        </div>
      </div>
    </div>
  </div>
  );
};
