import React from 'react';
import { Clock, ShieldAlert } from 'lucide-react';
import { billingAdminStyles } from '../../../styles/billing-admin.styles';

export const DunningSchedulePanel: React.FC = () => {
  const steps = [
    { day: 'Day 0', action: 'Automated Invoice Generation & Primary Card Charge', status: 'Instant' },
    { day: 'Day 3', action: 'Retry 1: Smart Gateway Routing (Fallback card charge)', status: 'Automated' },
    { day: 'Day 5', action: 'Retry 2: Customer Email Notification & Payment Update Link', status: 'Automated' },
    { day: 'Day 7', action: 'Final Retry & Grace Period Warning (Read-only threshold)', status: 'Automated' },
    { day: 'Day 14', action: 'Account Downgrade & Tenant Quota Suspension', status: 'Enforced' },
  ];

  return (
    <div className={billingAdminStyles.card}>
      <div className={billingAdminStyles.cardHeader}>
        <div>
          <h2 className={billingAdminStyles.cardTitle}>
            <Clock className="w-4 h-4 text-emerald-600" />
            <span>Automated Dunning &amp; Involuntary Churn Recovery</span>
          </h2>
          <p className={billingAdminStyles.cardSubtitle}>
            Smart retry schedules, payment failure recovery, and subscription grace windows
          </p>
        </div>
        <span className={billingAdminStyles.badgeGreen}>Smart Retries Enabled</span>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-5 gap-3">
        {steps.map((s, idx) => (
          <div key={idx} className="p-3 rounded-xl border border-slate-200 bg-slate-50 space-y-1 text-xs">
            <span className="font-mono font-bold text-emerald-700">{s.day}</span>
            <p className="text-[11px] text-slate-600 font-medium leading-tight">{s.action}</p>
            <span className="text-[10px] text-slate-400 block pt-1">{s.status}</span>
          </div>
        ))}
      </div>
    </div>
  );
};
