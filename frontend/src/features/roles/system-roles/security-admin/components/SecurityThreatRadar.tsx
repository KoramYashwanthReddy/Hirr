import React from 'react';
import { Shield, Lock, UserX, FileCheck2 } from 'lucide-react';
import { SecurityThreatData } from '../types/security-admin.types';
import { securityAdminStyles } from '../styles/security-admin.styles';

interface SecurityThreatRadarProps {
  data: SecurityThreatData;
}

export const SecurityThreatRadar: React.FC<SecurityThreatRadarProps> = ({ data }) => {
  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      <div className={securityAdminStyles.card}>
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-emerald-50 text-emerald-600">
            <Lock className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider">MFA Enforcement</div>
            <div className="text-xl font-bold font-display text-slate-900 mt-0.5">{data.mfaEnforcementPct}%</div>
          </div>
        </div>
        <div className="text-[11px] text-slate-500 mt-3 pt-2 border-t border-slate-100">
          Strict WebAuthn &amp; TOTP enforced
        </div>
      </div>

      <div className={securityAdminStyles.card}>
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-rose-50 text-rose-600">
            <UserX className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider">Blocked IPs (Edge)</div>
            <div className="text-xl font-bold font-display text-slate-900 mt-0.5">{data.blockedIpAddressesCount}</div>
          </div>
        </div>
        <div className="text-[11px] text-slate-500 mt-3 pt-2 border-t border-slate-100">
          Automated rate limit &amp; geo ACLs
        </div>
      </div>

      <div className={securityAdminStyles.card}>
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-amber-50 text-amber-600">
            <Shield className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider">Failed Logins (1h)</div>
            <div className="text-xl font-bold font-display text-slate-900 mt-0.5">{data.failedLoginsLastHour}</div>
          </div>
        </div>
        <div className="text-[11px] text-slate-500 mt-3 pt-2 border-t border-slate-100">
          Zero credential stuffing indicators
        </div>
      </div>

      <div className={securityAdminStyles.card}>
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-sky-50 text-sky-600">
            <FileCheck2 className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider">TLS / SSL Certs</div>
            <div className="text-xl font-bold font-display text-slate-900 mt-0.5">{data.certificatesValidCount} Valid</div>
          </div>
        </div>
        <div className="text-[11px] text-slate-500 mt-3 pt-2 border-t border-slate-100">
          Zero certificates expiring soon
        </div>
      </div>
    </div>
  );
};
