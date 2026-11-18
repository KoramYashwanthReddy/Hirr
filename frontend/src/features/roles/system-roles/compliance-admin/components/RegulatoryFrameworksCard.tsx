import React from 'react';
import { Shield, CheckCircle2, AlertCircle } from 'lucide-react';
import { RegulatoryFrameworkItem } from '../types/compliance-admin.types';
import { complianceAdminStyles } from '../styles/compliance-admin.styles';

interface RegulatoryFrameworksCardProps {
  frameworks: RegulatoryFrameworkItem[];
}

export const RegulatoryFrameworksCard: React.FC<RegulatoryFrameworksCardProps> = ({ frameworks }) => {
  return (
    <div className={complianceAdminStyles.card}>
      <div className={complianceAdminStyles.cardHeader}>
        <div>
          <h2 className={complianceAdminStyles.cardTitle}>
            <Shield className="w-4 h-4 text-indigo-600" />
            <span>Statutory &amp; Regulatory Framework Attestations</span>
          </h2>
          <p className={complianceAdminStyles.cardSubtitle}>
            Continuous monitoring for SOC-2 Type II, DPDP, GDPR, and Indian Corporate Laws
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {frameworks.map((fw) => (
          <div key={fw.name} className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 flex flex-col justify-between">
            <div>
              <div className="flex items-center justify-between mb-1.5">
                <span className="text-sm font-bold text-slate-900">{fw.name}</span>
                <span
                  className={
                    fw.status === 'COMPLIANT'
                      ? complianceAdminStyles.badgeGreen
                      : complianceAdminStyles.badgeAmber
                  }
                >
                  {fw.status}
                </span>
              </div>
              <p className="text-xs text-slate-500 leading-relaxed">{fw.standard}</p>
            </div>

            <div className="mt-4 pt-3 border-t border-slate-100">
              <div className="flex items-center justify-between text-xs font-semibold text-slate-700 mb-1">
                <span>Compliance Level</span>
                <span className="font-mono text-indigo-600">{fw.compliancePct}%</span>
              </div>
              <div className="w-full h-1.5 bg-slate-200 rounded-full overflow-hidden">
                <div
                  className="h-full bg-indigo-600 rounded-full transition-all"
                  style={{ width: `${fw.compliancePct}%` }}
                />
              </div>
              <div className="text-[11px] text-slate-400 mt-2">Last Audit: {fw.lastAuditDate}</div>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
