import React from 'react';
import { Eye, Clock, Sparkles } from 'lucide-react';
import { complianceAdminStyles } from '../styles/compliance-admin.styles';

interface AccessibilitySlaMatrixProps {
  wcagScore: number;
  slaTarget: string;
}

export const AccessibilitySlaMatrix: React.FC<AccessibilitySlaMatrixProps> = ({
  wcagScore,
  slaTarget,
}) => {
  return (
    <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
      <div className={complianceAdminStyles.card}>
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-sky-50 text-sky-600">
            <Eye className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider">
              Accessibility Telemetry
            </div>
            <div className="text-xl font-bold font-display text-slate-900 mt-0.5">
              {wcagScore}% WCAG 2.2 AA
            </div>
          </div>
        </div>
        <p className="text-xs text-slate-500 mt-3 pt-2 border-t border-slate-100">
          Color contrast ratio &gt; 4.5:1 across dark/light themes &bull; Zero keyboard traps detected
        </p>
      </div>

      <div className={complianceAdminStyles.card}>
        <div className="flex items-center gap-3">
          <div className="p-2.5 rounded-xl bg-indigo-50 text-indigo-600">
            <Clock className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-slate-500 uppercase tracking-wider">
              Verification SLA Performance
            </div>
            <div className="text-xl font-bold font-display text-slate-900 mt-0.5">{slaTarget}</div>
          </div>
        </div>
        <p className="text-xs text-slate-500 mt-3 pt-2 border-t border-slate-100">
          Statutory verification turnaround guaranteed under platform enterprise SLA
        </p>
      </div>
    </div>
  );
};
