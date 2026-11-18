import React from 'react';
import { ShieldCheck, RefreshCw, FileText, CheckCircle2, Clock } from 'lucide-react';
import { ComplianceOverviewData } from '../types/compliance-admin.types';
import { complianceAdminStyles } from '../styles/compliance-admin.styles';

interface ComplianceAdminHeaderProps {
  data: ComplianceOverviewData;
  isLoading: boolean;
  onRefresh: () => void;
}

export const ComplianceAdminHeader: React.FC<ComplianceAdminHeaderProps> = ({
  data,
  isLoading,
  onRefresh,
}) => {
  return (
    <div className={complianceAdminStyles.headerBanner}>
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-sky-400">
            <ShieldCheck className="w-4 h-4" />
            <span>Statutory Governance &amp; Regulatory Compliance</span>
            <span className="text-slate-400">&bull;</span>
            <span className="text-slate-300">Role: COMPLIANCE_ADMIN</span>
          </div>

          <h1 className="text-2xl font-bold font-display tracking-tight text-white mt-1.5 flex items-center gap-3">
            <span>Enterprise Compliance Dossier: {data.companyName}</span>
            <span className="text-xs font-mono font-medium text-slate-300 bg-white/10 px-2.5 py-1 rounded-md border border-white/10">
              {data.caseId}
            </span>
          </h1>

          <p className="text-xs text-slate-300 mt-1.5 max-w-2xl leading-relaxed">
            Statutory Pipeline Progress: {data.overallProgressPct}% &bull; Target SLA: {data.slaTurnaroundTarget} &bull;
            SOC-2 Readiness: {data.soc2ReadinessPct}% &bull; Zero regulatory non-compliance findings.
          </p>
        </div>

        <div className="flex items-center gap-3 self-end md:self-center">
          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/20 text-white border border-white/20 transition-all cursor-pointer disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-sky-400 ${isLoading ? 'animate-spin' : ''}`} />
            <span>{isLoading ? 'Verifying...' : 'Verify Status'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};
