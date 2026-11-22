import React from 'react';
import {
  Calendar,
  Globe,
  Mail,
  ShieldAlert,
  ShieldCheck,
  CheckCircle2,
  XCircle,
  AlertTriangle,
  ExternalLink,
  CopyCheck,
} from 'lucide-react';
import { CompanyVerificationItem } from '../../types/system-admin.types';

export interface SystemAdminVerificationCardProps {
  verification: CompanyVerificationItem;
  onSelectVerification?: (item: CompanyVerificationItem) => void;
}

export const SystemAdminVerificationCard: React.FC<SystemAdminVerificationCardProps> = ({
  verification,
  onSelectVerification,
}) => {
  const initials = (verification.companyName || 'CO')
    .split(' ')
    .map((n) => n[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  const getRiskBadge = (level?: string, score?: number) => {
    switch (level) {
      case 'HIGH':
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-xs font-bold bg-rose-100 text-rose-800 border border-rose-300">
            <ShieldAlert className="w-3 h-3 text-rose-600" />
            <span>High Risk ({score ?? 80})</span>
          </span>
        );
      case 'MEDIUM':
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-xs font-bold bg-amber-100 text-amber-800 border border-amber-300">
            <AlertTriangle className="w-3 h-3 text-amber-600" />
            <span>Medium Risk ({score ?? 25})</span>
          </span>
        );
      default:
        return (
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded text-xs font-bold bg-emerald-100 text-emerald-800 border border-emerald-300">
            <ShieldCheck className="w-3 h-3 text-emerald-600" />
            <span>Low Risk ({score ?? 5})</span>
          </span>
        );
    }
  };

  const getStatusBadge = (status: string) => {
    switch (status) {
      case 'APPROVED':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-bold bg-emerald-100 text-emerald-900 border border-emerald-300">
            <CheckCircle2 className="w-3 h-3 text-emerald-600" />
            <span>Approved</span>
          </span>
        );
      case 'REJECTED':
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-bold bg-rose-100 text-rose-900 border border-rose-300">
            <XCircle className="w-3 h-3 text-rose-600" />
            <span>Rejected</span>
          </span>
        );
      default:
        return (
          <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-bold bg-blue-100 text-blue-900 border border-blue-300">
            <span>{status.replace(/_/g, ' ')}</span>
          </span>
        );
    }
  };

  const createdDate = verification.createdAt
    ? new Date(verification.createdAt).toISOString().split('T')[0]
    : '2026-11-18';

  return (
    <div className="relative h-[165px] w-full group">
      <div
        onClick={() => onSelectVerification?.(verification)}
        className="absolute inset-x-0 top-0 bg-white rounded-2xl p-4 border border-slate-200/90 shadow-2xs min-h-[165px] flex flex-col justify-between transition-all duration-300 ease-[cubic-bezier(0.16,1,0.3,1)] group-hover:shadow-2xl group-hover:border-blue-400 group-hover:scale-[1.02] group-hover:z-30 group-hover:-translate-y-1.5 cursor-pointer"
      >
        {/* Top: Identity, Risk, Status */}
        <div>
          <div className="flex items-start justify-between gap-2.5">
            <div className="flex items-center gap-3 min-w-0">
              <div className="w-10 h-10 rounded-xl bg-blue-600 text-white font-bold text-xs flex items-center justify-center shrink-0 shadow-xs">
                {initials}
              </div>
              <div className="min-w-0">
                <div className="font-bold text-slate-900 text-sm truncate leading-snug">
                  {verification.companyName}
                </div>
                <div className="text-[11px] font-mono text-slate-400 truncate">
                  {verification.domain || 'enterprise.hyrr.internal'}
                </div>
              </div>
            </div>
            {getStatusBadge(verification.status)}
          </div>

          <div className="mt-2.5 flex items-center gap-2">
            {getRiskBadge(verification.riskLevel, verification.riskScore)}
            <span className="inline-flex items-center gap-1 text-[11px] font-medium text-slate-500 truncate">
              <Mail className="w-3 h-3 text-slate-400 shrink-0" />
              <span className="truncate">{verification.ownerEmail}</span>
            </span>
          </div>
        </div>

        {/* Resting Bottom Bar: Owner name & Submission date */}
        <div className="pt-2.5 border-t border-slate-100 flex items-center justify-between gap-2">
          <span className="text-[11px] font-semibold text-slate-700 truncate">
            Owner: <strong className="font-bold text-slate-900">{verification.ownerName || 'Corporate Owner'}</strong>
          </span>
          <span className="text-[11px] font-mono text-slate-400 flex items-center gap-1 shrink-0">
            <Calendar className="w-3 h-3 text-slate-400" />
            <span>{createdDate}</span>
          </span>
        </div>

        {/* Microsoft Store Style Smooth Hover Expansion: Shows Automated KYB Signals */}
        <div className="grid grid-rows-[0fr] group-hover:grid-rows-[1fr] transition-[grid-template-rows] duration-300 ease-[cubic-bezier(0.16,1,0.3,1)]">
          <div className="overflow-hidden">
            <div className="pt-3 opacity-0 -translate-y-2 group-hover:opacity-100 group-hover:translate-y-0 transition-all duration-300 ease-out delay-75 space-y-2.5">
              {/* Automated Signals Grid */}
              <div className="grid grid-cols-2 gap-2 text-[11px] bg-slate-50 p-2.5 rounded-xl border border-slate-100">
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <Globe className={`w-3.5 h-3.5 shrink-0 ${verification.domainMatched ? 'text-emerald-600' : 'text-amber-600'}`} />
                  <span className="truncate font-medium">{verification.domainMatched ? 'DNS: Matched' : 'DNS: Mismatch'}</span>
                </div>
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <Mail className={`w-3.5 h-3.5 shrink-0 ${verification.emailVerified ? 'text-emerald-600' : 'text-slate-400'}`} />
                  <span className="truncate font-medium">{verification.emailVerified ? 'Email Verified' : 'Email Unverified'}</span>
                </div>
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <CheckCircle2 className={`w-3.5 h-3.5 shrink-0 ${verification.websiteVerified ? 'text-emerald-600' : 'text-slate-400'}`} />
                  <span className="truncate font-medium">{verification.websiteVerified ? 'Website Verified' : 'No Web Signal'}</span>
                </div>
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <CopyCheck className="w-3.5 h-3.5 text-indigo-600 shrink-0" />
                  <span className="truncate font-medium">{verification.duplicateCheckStatus || 'Unique Entity'}</span>
                </div>
              </div>

              {/* Action Button: Opens the complete review page on click */}
              <div className="flex items-center gap-2 pt-0.5">
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onSelectVerification?.(verification);
                  }}
                  className="flex-1 py-1.5 px-3 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs transition-colors cursor-pointer flex items-center justify-center gap-1.5 shadow-xs shadow-blue-600/20"
                >
                  <span>Review KYB Case &amp; Decision</span>
                  <ExternalLink className="w-3 h-3" />
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
