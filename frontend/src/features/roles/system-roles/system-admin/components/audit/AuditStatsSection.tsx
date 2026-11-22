import React from 'react';
import { ScrollText, ShieldAlert, UserCheck, AlertTriangle, ShieldCheck, RefreshCw } from 'lucide-react';
import { AuditLogStats, AuditVerificationResult } from '../../types/system-admin.types';

export interface AuditStatsSectionProps {
  stats: AuditLogStats | null;
  verification: AuditVerificationResult | null;
  isVerifying: boolean;
  onVerify: () => void;
  isLoading: boolean;
}

export const AuditStatsSection: React.FC<AuditStatsSectionProps> = ({
  stats,
  verification,
  isVerifying,
  onVerify,
  isLoading,
}) => {
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* 1. Total Audit Ledger Records */}
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
          <div>
            <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Total Ledger Records</div>
            <div className="mt-1 font-display font-bold text-2xl text-slate-900">
              {isLoading ? '...' : (stats?.totalLogs ?? 0)}
            </div>
            <div className="text-[11px] text-slate-500 font-medium mt-0.5">immutable events recorded</div>
          </div>
          <div className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0 border border-blue-200">
            <ScrollText className="w-5 h-5" />
          </div>
        </div>

        {/* 2. Security Events */}
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
          <div>
            <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Security Events</div>
            <div className="mt-1 font-display font-bold text-2xl text-indigo-600">
              {isLoading ? '...' : (stats?.securityEvents ?? 0)}
            </div>
            <div className="text-[11px] text-slate-500 font-medium mt-0.5">auth &amp; session checkpoints</div>
          </div>
          <div className="w-10 h-10 rounded-xl bg-indigo-50 text-indigo-600 flex items-center justify-center shrink-0 border border-indigo-200">
            <ShieldAlert className="w-5 h-5" />
          </div>
        </div>

        {/* 3. Admin Operations */}
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
          <div>
            <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Admin Actions</div>
            <div className="mt-1 font-display font-bold text-2xl text-slate-800">
              {isLoading ? '...' : (stats?.adminActions ?? 0)}
            </div>
            <div className="text-[11px] text-slate-500 font-medium mt-0.5">privileged modifications</div>
          </div>
          <div className="w-10 h-10 rounded-xl bg-slate-50 text-slate-700 flex items-center justify-center shrink-0 border border-slate-200">
            <UserCheck className="w-5 h-5" />
          </div>
        </div>

        {/* 4. Critical Severity Events */}
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-4 flex items-center justify-between">
          <div>
            <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">Critical Alerts</div>
            <div className="mt-1 font-display font-bold text-2xl text-rose-600">
              {isLoading ? '...' : (stats?.criticalEvents ?? 0)}
            </div>
            <div className="text-[11px] text-slate-500 font-medium mt-0.5">failures &amp; escalations</div>
          </div>
          <div className="w-10 h-10 rounded-xl bg-rose-50 text-rose-600 flex items-center justify-center shrink-0 border border-rose-200">
            <AlertTriangle className="w-5 h-5" />
          </div>
        </div>
      </div>

      {/* Cryptographic SHA-256 Ledger Health & Verification Strip */}
      <div className="p-4 rounded-2xl border border-slate-200/90 bg-gradient-to-r from-slate-900 via-slate-800 to-indigo-950 text-white shadow-xs flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-xl bg-white/10 border border-white/20 flex items-center justify-center text-emerald-400 shrink-0">
            <ShieldCheck className="w-5 h-5" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <span className="text-xs font-bold font-display uppercase tracking-wider text-slate-300">
                Cryptographic Integrity Verification
              </span>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-bold bg-emerald-500/20 text-emerald-300 border border-emerald-500/30">
                SHA-256 Linked
              </span>
            </div>
            <p className="text-[11px] text-slate-400 mt-0.5">
              {verification ? (
                <>Status: <strong className="text-emerald-300">{verification.status}</strong> &bull; Verified by {verification.verifiedBy} in {verification.durationMs}ms</>
              ) : (
                'All audit records are sealed with SHA-256 cryptographic hashes guaranteeing append-only non-repudiation.'
              )}
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={onVerify}
          disabled={isVerifying}
          className="inline-flex items-center gap-2 px-3.5 py-2 rounded-xl bg-blue-600 hover:bg-blue-500 active:bg-blue-700 text-white text-xs font-bold transition-all shadow-xs cursor-pointer disabled:opacity-50 shrink-0"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isVerifying ? 'animate-spin' : ''}`} />
          <span>{isVerifying ? 'Verifying Chain...' : 'Verify Cryptographic Chain'}</span>
        </button>
      </div>
    </div>
  );
};
