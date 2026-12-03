import React from 'react';
import { SecurityPostureSummary } from '../../../types/system-admin-security.types';
import { ShieldCheck, AlertTriangle, CheckCircle, ShieldAlert } from 'lucide-react';

interface Props {
  posture: SecurityPostureSummary | null;
  loading: boolean;
}

export const SecurityPostureKpiCards: React.FC<Props> = ({ posture, loading }) => {
  const score = posture?.securityScore ?? 100;
  const isHardened = (posture?.postureStatus || 'HARDENED') === 'HARDENED';

  const cards = [
    {
      label: 'SECURITY POSTURE SCORE',
      value: loading ? '...' : `${score.toFixed(1)}%`,
      badge: isHardened ? 'HARDENED' : 'DEGRADED',
      badgeColor: isHardened ? 'bg-emerald-50 text-emerald-700 border-emerald-200' : 'bg-rose-50 text-rose-700 border-rose-200',
      desc: isHardened ? 'Zero critical vulnerabilities detected' : 'Action required on critical items',
      icon: ShieldCheck,
      iconBg: 'bg-emerald-50 text-emerald-600',
    },
    {
      label: 'TOTAL FINDINGS',
      value: loading ? '...' : (posture?.totalFindingsCount ?? 0),
      badge: `${posture?.criticalAlertsCount ?? 0} Critical`,
      badgeColor: 'bg-rose-50 text-rose-700 border-rose-200',
      desc: `${posture?.highAlertsCount ?? 0} High, ${posture?.mediumAlertsCount ?? 0} Medium`,
      icon: AlertTriangle,
      iconBg: 'bg-amber-50 text-amber-600',
    },
    {
      label: 'REMEDIATED & VERIFIED',
      value: loading ? '...' : (posture?.verifiedFindingsCount ?? 0),
      badge: `${posture?.remediatedFindingsCount ?? 0} Fixed`,
      badgeColor: 'bg-blue-50 text-blue-700 border-blue-200',
      desc: 'Cryptographically verified remediations',
      icon: CheckCircle,
      iconBg: 'bg-blue-50 text-blue-600',
    },
    {
      label: 'SECURITY PROTECTIONS',
      value: loading ? '...' : 'Fail-Closed',
      badge: posture?.antiIdorProtection ? 'Anti-IDOR Active' : 'Audited',
      badgeColor: 'bg-purple-50 text-purple-700 border-purple-200',
      desc: `${posture?.totalAuditViolationsBlocked ?? 0} violation attempts blocked`,
      icon: ShieldAlert,
      iconBg: 'bg-purple-50 text-purple-600',
    },
  ];

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      {cards.map((c, i) => {
        const Icon = c.icon;
        return (
          <div key={i} className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs flex flex-col justify-between">
            <div className="flex items-center justify-between">
              <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">{c.label}</span>
              <div className={`p-2 rounded-xl ${c.iconBg}`}>
                <Icon className="w-4 h-4" />
              </div>
            </div>
            <div className="mt-3 flex items-baseline gap-2">
              <span className="text-2xl font-bold font-space-grotesk text-slate-900">{c.value}</span>
              <span className={`text-[10px] font-semibold px-2 py-0.5 rounded-full border ${c.badgeColor}`}>
                {c.badge}
              </span>
            </div>
            <p className="text-xs text-slate-500 mt-2">{c.desc}</p>
          </div>
        );
      })}
    </div>
  );
};
