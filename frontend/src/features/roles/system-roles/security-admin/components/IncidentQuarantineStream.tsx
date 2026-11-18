import React from 'react';
import { AlertCircle, Ban, CheckCircle2, ShieldAlert } from 'lucide-react';
import { SecurityIncidentItem } from '../types/security-admin.types';
import { securityAdminStyles } from '../styles/security-admin.styles';

interface IncidentQuarantineStreamProps {
  events: SecurityIncidentItem[];
  isExecuting: boolean;
  onQuarantine: (incidentId: string) => void;
}

export const IncidentQuarantineStream: React.FC<IncidentQuarantineStreamProps> = ({
  events,
  isExecuting,
  onQuarantine,
}) => {
  return (
    <div className={securityAdminStyles.card}>
      <div className={securityAdminStyles.cardHeader}>
        <div>
          <h2 className={securityAdminStyles.cardTitle}>
            <AlertCircle className="w-4 h-4 text-rose-600" />
            <span>Real-Time Security Threat Stream &amp; Quarantine</span>
          </h2>
          <p className={securityAdminStyles.cardSubtitle}>
            Live anomaly detection with instant session isolation and IP ACL quarantine
          </p>
        </div>
      </div>

      <div className="space-y-3">
        {events.map((evt) => {
          const isInvestigating = evt.status === 'INVESTIGATING';
          return (
            <div
              key={evt.id}
              className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4"
            >
              <div className="flex items-start gap-3">
                <div
                  className={`p-2 rounded-lg mt-0.5 ${
                    evt.severity === 'HIGH'
                      ? 'bg-rose-100 text-rose-700'
                      : evt.severity === 'MEDIUM'
                      ? 'bg-amber-100 text-amber-700'
                      : 'bg-slate-200 text-slate-700'
                  }`}
                >
                  <ShieldAlert className="w-4 h-4" />
                </div>
                <div>
                  <div className="flex items-center gap-2">
                    <span className="font-mono text-xs font-bold text-slate-900">{evt.id}</span>
                    <span className="text-xs font-semibold text-slate-700">&bull; {evt.type}</span>
                    <span
                      className={
                        evt.severity === 'HIGH'
                          ? securityAdminStyles.badgeRed
                          : evt.severity === 'MEDIUM'
                          ? securityAdminStyles.badgeAmber
                          : securityAdminStyles.badgeNeutral
                      }
                    >
                      {evt.severity}
                    </span>
                  </div>
                  <div className="text-xs text-slate-500 mt-1">
                    Target: <span className="font-mono text-slate-700">{evt.target}</span> (IP:{' '}
                    <span className="font-mono text-slate-700">{evt.ipAddress}</span>) &bull;{' '}
                    <span>{evt.timestamp}</span>
                  </div>
                </div>
              </div>

              <div>
                {isInvestigating ? (
                  <button
                    type="button"
                    onClick={() => onQuarantine(evt.id)}
                    disabled={isExecuting}
                    className={securityAdminStyles.buttonDanger}
                  >
                    <Ban className="w-3.5 h-3.5" />
                    <span>Quarantine IP</span>
                  </button>
                ) : (
                  <span className={securityAdminStyles.badgeGreen}>
                    <CheckCircle2 className="w-3 h-3" />
                    <span>{evt.status}</span>
                  </span>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
