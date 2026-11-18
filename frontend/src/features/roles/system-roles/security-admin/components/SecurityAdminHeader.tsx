import React from 'react';
import { ShieldCheck, RefreshCw, AlertOctagon, KeyRound } from 'lucide-react';
import { SecurityThreatData } from '../types/security-admin.types';
import { securityAdminStyles } from '../styles/security-admin.styles';

interface SecurityAdminHeaderProps {
  data: SecurityThreatData;
  isLoading: boolean;
  onRefresh: () => void;
}

export const SecurityAdminHeader: React.FC<SecurityAdminHeaderProps> = ({
  data,
  isLoading,
  onRefresh,
}) => {
  const isDefcon = data.threatLevel !== 'LOW';

  return (
    <div className={securityAdminStyles.headerBanner}>
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-rose-400">
            <ShieldCheck className="w-4 h-4" />
            <span>Identity &amp; Enterprise Security Operations Center</span>
            <span className="text-slate-500">&bull;</span>
            <span className="text-slate-300">Role: SECURITY_ADMIN</span>
          </div>

          <h1 className="text-2xl font-bold font-display tracking-tight text-white mt-1.5 flex items-center gap-3">
            <span>Security Posture &amp; IAM Quarantine</span>
            <span
              className={`inline-flex items-center gap-1 px-3 py-1 rounded-full text-xs font-semibold ${
                !isDefcon
                  ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-400/30'
                  : 'bg-rose-500/20 text-rose-300 border border-rose-400/30'
              }`}
            >
              <AlertOctagon className="w-3.5 h-3.5" />
              <span>THREAT LEVEL: {data.threatLevel}</span>
            </span>
          </h1>

          <p className="text-xs text-slate-300 mt-1.5 max-w-2xl leading-relaxed">
            MFA Enforcement: {data.mfaEnforcementPct}% &bull; Active Incidents: {data.activeIncidentsCount} &bull;
            Blocked Edge IPs: {data.blockedIpAddressesCount}. Zero unauthorized privilege escalation detected.
          </p>
        </div>

        <div className="flex items-center gap-3 self-end md:self-center">
          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/20 text-white border border-white/20 transition-all cursor-pointer disabled:opacity-50"
          >
            <RefreshCw className={`w-3.5 h-3.5 text-rose-400 ${isLoading ? 'animate-spin' : ''}`} />
            <span>{isLoading ? 'Scanning...' : 'Scan Threats'}</span>
          </button>
        </div>
      </div>
    </div>
  );
};
