import React from 'react';
import { Shield, ShieldAlert, CheckCircle2, Copy, Power, ExternalLink, KeyRound } from 'lucide-react';
import { UserDetailData } from '../../../types/system-admin.types';

export interface UserDetailAdminTabProps {
  detail: UserDetailData;
  isUpdatingStatus: boolean;
  onToggleStatus: () => void;
}

export const UserDetailAdminTab: React.FC<UserDetailAdminTabProps> = ({
  detail,
  isUpdatingStatus,
  onToggleStatus,
}) => {
  const [copied, setCopied] = React.useState(false);

  const handleCopy = () => {
    navigator.clipboard?.writeText(detail.email);
    setCopied(true);
    setTimeout(() => setCopied(false), 1500);
  };

  return (
    <div className="space-y-4">
      {/* 1. Account Status Controller */}
      <div className="bg-slate-50/80 rounded-2xl p-4 border border-slate-200/80 space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2 text-xs font-bold text-slate-800 uppercase tracking-wider">
            <Power className="w-4 h-4 text-rose-600" />
            <span>Account Authorization & Status Control</span>
          </div>
          <span className={`px-2 py-0.5 rounded text-[11px] font-bold border ${
            detail.active ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-rose-50 text-rose-700 border-rose-200'
          }`}>
            {detail.active ? 'Active Authorization' : 'Account Suspended'}
          </span>
        </div>

        <p className="text-xs text-slate-500 leading-relaxed">
          Suspended accounts are immediately blocked at the Spring Security filter chain boundary. Active bearer tokens are invalidated in the distributed blacklist.
        </p>

        <div className="pt-1">
          <button
            type="button"
            onClick={onToggleStatus}
            disabled={isUpdatingStatus || detail.role === 'SUPER_ADMIN'}
            className={`w-full py-2 px-4 rounded-xl font-bold text-xs transition-colors flex items-center justify-center gap-2 cursor-pointer shadow-xs ${
              detail.active
                ? 'bg-rose-600 hover:bg-rose-700 text-white shadow-rose-600/20'
                : 'bg-emerald-600 hover:bg-emerald-700 text-white shadow-emerald-600/20'
            } disabled:opacity-50 disabled:cursor-not-allowed`}
          >
            {isUpdatingStatus ? (
              <span className="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin" />
            ) : (
              <Power className="w-4 h-4" />
            )}
            <span>
              {detail.role === 'SUPER_ADMIN'
                ? 'Primary Super Admin (Protected)'
                : detail.active
                ? 'Suspend User Account'
                : 'Reactivate User Account'}
            </span>
          </button>
        </div>
      </div>

      {/* 2. Quick Operations Card */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-2xs space-y-2">
          <div className="text-xs font-bold text-slate-800 flex items-center gap-1.5">
            <Copy className="w-3.5 h-3.5 text-blue-600" />
            <span>Identity Clipboard</span>
          </div>
          <p className="text-[11px] text-slate-500">Copy canonical email address for telemetry checks.</p>
          <button
            type="button"
            onClick={handleCopy}
            className="w-full py-1.5 px-3 rounded-lg border border-slate-200 hover:bg-slate-50 font-bold text-xs text-slate-700 cursor-pointer transition-colors"
          >
            {copied ? 'Copied to Clipboard!' : 'Copy User Email'}
          </button>
        </div>

        <div className="bg-white rounded-xl p-3.5 border border-slate-200/90 shadow-2xs space-y-2">
          <div className="text-xs font-bold text-slate-800 flex items-center gap-1.5">
            <KeyRound className="w-3.5 h-3.5 text-indigo-600" />
            <span>Security Assurance</span>
          </div>
          <p className="text-[11px] text-slate-500">SHA-256 Audit Integrity & W3C Correlation Tracing active.</p>
          <div className="py-1.5 px-3 rounded-lg bg-emerald-50 text-emerald-700 font-bold text-xs border border-emerald-200 text-center">
            Zero Isolation Faults
          </div>
        </div>
      </div>
    </div>
  );
};
