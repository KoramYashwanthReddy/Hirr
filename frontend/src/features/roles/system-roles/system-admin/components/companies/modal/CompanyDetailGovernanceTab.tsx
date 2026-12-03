import React from 'react';
import {
  ShieldAlert, ShieldCheck, CheckCircle2, XCircle, AlertTriangle,
  RotateCcw, Lock, Unlock, Database, Cpu,
} from 'lucide-react';
import { CompanyDetailData } from '../../../types/system-admin.types';

export interface CompanyDetailGovernanceTabProps {
  company: CompanyDetailData;
  isUpdating: boolean;
  onUpdateStatus: (status: string) => void;
  onToggleVerification: () => void;
}

export const CompanyDetailGovernanceTab: React.FC<CompanyDetailGovernanceTabProps> = ({
  company,
  isUpdating,
  onUpdateStatus,
  onToggleVerification,
}) => {
  const isVerified = company.verification === 'VERIFIED';
  const isActive = company.status === 'ACTIVE';

  return (
    <div className="space-y-6">
      {/* 1. KYC / KYB Verification Compliance Control */}
      <div className="p-4 rounded-2xl border border-slate-200 bg-white shadow-2xs space-y-3">
        <div className="flex items-start justify-between gap-3">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <ShieldCheck className="w-4 h-4 text-blue-600" />
              <h4 className="font-bold text-slate-900 text-xs">KYB Verification Status</h4>
            </div>
            <p className="text-[11px] text-slate-500">
              Control whether this organization is marked as verified for public job publishing and candidate outreach.
            </p>
          </div>
          <span className={`px-2.5 py-1 rounded-full text-xs font-bold border ${
            isVerified ? 'bg-emerald-50 text-emerald-800 border-emerald-200' : 'bg-amber-50 text-amber-800 border-amber-200'
          }`}>
            {company.verification || 'UNVERIFIED'}
          </span>
        </div>

        <div className="pt-2 flex flex-wrap items-center gap-3">
          <button
            type="button"
            disabled={isUpdating}
            onClick={onToggleVerification}
            className={`px-4 py-2 rounded-xl text-xs font-bold transition-all cursor-pointer flex items-center gap-1.5 shadow-xs disabled:opacity-50 ${
              isVerified
                ? 'bg-amber-600 hover:bg-amber-700 text-white shadow-amber-600/20'
                : 'bg-emerald-600 hover:bg-emerald-700 text-white shadow-emerald-600/20'
            }`}
          >
            {isVerified ? (
              <>
                <XCircle className="w-3.5 h-3.5" />
                <span>Revoke Verification (Mark Unverified)</span>
              </>
            ) : (
              <>
                <CheckCircle2 className="w-3.5 h-3.5" />
                <span>Verify Organization (Approve KYB)</span>
              </>
            )}
          </button>

          <a
            href={`/system-admin/verification/${company.id}`}
            className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold transition-colors cursor-pointer flex items-center gap-1.5 shadow-xs shadow-blue-600/20"
          >
            <ShieldCheck className="w-3.5 h-3.5" />
            <span>Open Multi-Stage Verification Pipeline</span>
          </a>
        </div>
      </div>

      {/* 2. Workspace Status Lifecycle Management */}
      <div className="p-4 rounded-2xl border border-slate-200 bg-white shadow-2xs space-y-3">
        <div className="flex items-start justify-between gap-3">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <Lock className="w-4 h-4 text-blue-600" />
              <h4 className="font-bold text-slate-900 text-xs">Tenant Workspace Lifecycle</h4>
            </div>
            <p className="text-[11px] text-slate-500">
              Active workspaces allow team members to log in and post jobs. Suspended workspaces block tenant access immediately.
            </p>
          </div>
          <span className={`px-2.5 py-1 rounded-full text-xs font-bold border ${
            isActive ? 'bg-emerald-50 text-emerald-800 border-emerald-200' : 'bg-rose-50 text-rose-800 border-rose-200'
          }`}>
            {company.status || 'ACTIVE'}
          </span>
        </div>

        <div className="pt-2 flex items-center gap-3">
          {isActive ? (
            <button
              type="button"
              disabled={isUpdating}
              onClick={() => onUpdateStatus('SUSPENDED')}
              className="px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white font-bold text-xs transition-colors cursor-pointer flex items-center gap-1.5 shadow-xs shadow-rose-600/20 disabled:opacity-50"
            >
              <Lock className="w-3.5 h-3.5" />
              <span>Suspend Workspace</span>
            </button>
          ) : (
            <button
              type="button"
              disabled={isUpdating}
              onClick={() => onUpdateStatus('ACTIVE')}
              className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white font-bold text-xs transition-colors cursor-pointer flex items-center gap-1.5 shadow-xs shadow-emerald-600/20 disabled:opacity-50"
            >
              <Unlock className="w-3.5 h-3.5" />
              <span>Activate Workspace</span>
            </button>
          )}
        </div>
      </div>

      {/* 3. Multi-Tenant Architectural Isolation & Guardrails */}
      <div className="p-4 rounded-2xl border border-slate-200 bg-slate-50/50 space-y-2.5">
        <h4 className="text-xs font-bold font-display uppercase tracking-wider text-slate-500">
          Platform Architecture & Security Guardrails
        </h4>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-xs">
          <div className="p-2.5 rounded-xl bg-white border border-slate-100 flex items-center gap-2">
            <Database className="w-4 h-4 text-blue-600 shrink-0" />
            <div>
              <div className="font-bold text-slate-800">Tenant Isolation</div>
              <div className="text-[10px] text-slate-500">Row-level security filter with X-Company-ID</div>
            </div>
          </div>
          <div className="p-2.5 rounded-xl bg-white border border-slate-100 flex items-center gap-2">
            <Cpu className="w-4 h-4 text-emerald-600 shrink-0" />
            <div>
              <div className="font-bold text-slate-800">Subscription Tier</div>
              <div className="text-[10px] text-slate-500 font-mono">{company.companyType || 'GROWTH'} • Dedicated Rate Limits</div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
