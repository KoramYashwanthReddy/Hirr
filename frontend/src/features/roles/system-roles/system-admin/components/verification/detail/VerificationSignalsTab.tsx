import React from 'react';
import {
  Globe, Mail, CheckCircle2, XCircle, AlertTriangle, ShieldAlert,
  ShieldCheck, CopyCheck, AlertCircle,
} from 'lucide-react';
import { CompanyVerificationItem } from '../../../types/system-admin.types';

export interface VerificationSignalsTabProps {
  verification: CompanyVerificationItem;
}

export const VerificationSignalsTab: React.FC<VerificationSignalsTabProps> = ({ verification }) => {
  const riskScore = verification.riskScore ?? 0;
  const isHigh = verification.riskLevel === 'HIGH';
  const isMedium = verification.riskLevel === 'MEDIUM';

  return (
    <div className="space-y-6">
      {/* 1. Risk Score Gauge Card */}
      <div className="p-5 rounded-2xl border border-slate-200 bg-gradient-to-r from-slate-50 via-white to-blue-50/20 shadow-2xs flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <span className="text-xs font-bold font-display uppercase tracking-wider text-slate-400">
              Automated KYB Risk Assessment
            </span>
            <span className={`px-2 py-0.5 rounded text-[11px] font-bold border ${
              isHigh
                ? 'bg-rose-100 text-rose-800 border-rose-300'
                : isMedium
                ? 'bg-amber-100 text-amber-800 border-amber-300'
                : 'bg-emerald-100 text-emerald-800 border-emerald-300'
            }`}>
              {verification.riskLevel || 'LOW'} RISK
            </span>
          </div>
          <div className="mt-2 text-xs text-slate-600 max-w-xl leading-relaxed">
            Automated verification engine scans DNS MX records, public webmail registries, corporate entity databases, and domain WHOIS signatures.
          </div>
        </div>

        <div className="flex items-center gap-3 shrink-0 self-start sm:self-auto">
          <div className="text-right">
            <div className="font-mono text-2xl font-bold text-slate-900">{riskScore} / 100</div>
            <div className="text-[10px] text-slate-400 uppercase font-mono">Risk Index</div>
          </div>
          <div className={`w-12 h-12 rounded-2xl flex items-center justify-center font-bold ${
            isHigh ? 'bg-rose-600 text-white' : isMedium ? 'bg-amber-500 text-white' : 'bg-emerald-600 text-white'
          }`}>
            {isHigh ? <ShieldAlert className="w-6 h-6" /> : isMedium ? <AlertTriangle className="w-6 h-6" /> : <ShieldCheck className="w-6 h-6" />}
          </div>
        </div>
      </div>

      {/* 2. Flagged Risk Reasons */}
      {verification.riskReasons && verification.riskReasons.length > 0 && (
        <div className="p-4 rounded-2xl border border-amber-200 bg-amber-50/60 space-y-2">
          <div className="flex items-center gap-1.5 text-xs font-bold text-amber-900">
            <AlertCircle className="w-4 h-4 text-amber-600" />
            <span>Automated Risk Triggers Flagged</span>
          </div>
          <ul className="list-disc list-inside space-y-1 text-xs text-amber-800 pl-1">
            {verification.riskReasons.map((reason, idx) => (
              <li key={idx} className="font-medium">{reason}</li>
            ))}
          </ul>
        </div>
      )}

      {/* 3. 4-Pillar Automated Evidence Signals Grid */}
      <div>
        <h4 className="text-xs font-bold font-display uppercase tracking-wider text-slate-400 mb-3">
          Automated Identity &amp; Infrastructure Signals
        </h4>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
          {/* Domain Match */}
          <div className="p-3.5 rounded-xl border border-slate-100 bg-white shadow-2xs flex items-start gap-3">
            <div className={`p-2 rounded-lg shrink-0 ${verification.domainMatched ? 'bg-emerald-50 text-emerald-600' : 'bg-amber-50 text-amber-600'}`}>
              <Globe className="w-4 h-4" />
            </div>
            <div>
              <div className="font-bold text-slate-800">Domain &amp; DNS Consistency</div>
              <div className="text-[11px] text-slate-500 mt-0.5">
                {verification.domainMatched ? 'Domain matches registrant email domain.' : 'Mismatch: owner email domain differs from corporate domain.'}
              </div>
            </div>
          </div>

          {/* Email Verification */}
          <div className="p-3.5 rounded-xl border border-slate-100 bg-white shadow-2xs flex items-start gap-3">
            <div className={`p-2 rounded-lg shrink-0 ${verification.emailVerified ? 'bg-emerald-50 text-emerald-600' : 'bg-slate-100 text-slate-500'}`}>
              <Mail className="w-4 h-4" />
            </div>
            <div>
              <div className="font-bold text-slate-800">Corporate Email Verification</div>
              <div className="text-[11px] text-slate-500 mt-0.5">
                {verification.emailVerified ? 'Primary corporate mailbox confirmed via OTP challenge.' : 'Corporate email has not completed OTP handshake.'}
              </div>
            </div>
          </div>

          {/* Website Active */}
          <div className="p-3.5 rounded-xl border border-slate-100 bg-white shadow-2xs flex items-start gap-3">
            <div className={`p-2 rounded-lg shrink-0 ${verification.websiteVerified ? 'bg-emerald-50 text-emerald-600' : 'bg-slate-100 text-slate-500'}`}>
              <CheckCircle2 className="w-4 h-4" />
            </div>
            <div>
              <div className="font-bold text-slate-800">Live Website &amp; SSL Handshake</div>
              <div className="text-[11px] text-slate-500 mt-0.5">
                {verification.websiteVerified ? 'Verified active public website with valid TLS/SSL certificates.' : 'No active HTTPS response received from URL.'}
              </div>
            </div>
          </div>

          {/* Duplicate Entity Check */}
          <div className="p-3.5 rounded-xl border border-slate-100 bg-white shadow-2xs flex items-start gap-3">
            <div className="p-2 rounded-lg shrink-0 bg-blue-50 text-blue-600">
              <CopyCheck className="w-4 h-4" />
            </div>
            <div>
              <div className="font-bold text-slate-800">Duplicate Entity Screening</div>
              <div className="text-[11px] text-slate-500 mt-0.5">
                Status: <strong className="text-slate-700">{verification.duplicateCheckStatus || 'NO_MATCH'}</strong>. Cross-checked against all registered workspaces.
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
