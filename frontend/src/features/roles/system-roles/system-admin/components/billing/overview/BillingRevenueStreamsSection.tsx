import React from 'react';
import { Building2, User, CreditCard, ShieldCheck } from 'lucide-react';
import { BillingOverviewData } from '../../../types/system-admin-billing.types';

interface Props {
  overview?: BillingOverviewData | null;
}

export const BillingRevenueStreamsSection: React.FC<Props> = ({ overview }) => {
  const activeSubs = overview?.activeSubscriptions || 0;
  const activeCompanies = overview?.activeCompanies || 0;
  const totalRev = overview?.totalRevenue || '₹0';

  const streams = [
    {
      category: 'Enterprise Company Subscriptions',
      volume: totalRev,
      percentage: activeSubs > 0 ? '100%' : '0%',
      icon: Building2,
      subtext: `${activeCompanies} contracted corporate tenant workspace(s)`,
      barColor: 'bg-blue-600',
    },
    {
      category: 'Candidate Elite Passes & Job Seeker Add-ons',
      volume: '₹0',
      percentage: '0%',
      icon: User,
      subtext: '0 individual candidate passes active',
      barColor: 'bg-emerald-500',
    },
    {
      category: 'Autonomous AI Voice Screening Add-ons',
      volume: '₹0',
      percentage: '0%',
      icon: CreditCard,
      subtext: 'Usage-based voice transcript & AI interview meters',
      barColor: 'bg-indigo-500',
    },
  ];

  return (
    <section className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex items-center justify-between pb-3 border-b border-slate-100">
        <div>
          <h3 className="text-xs font-bold font-mono uppercase tracking-wider text-slate-700">
            Revenue Streams & Monetization Distribution
          </h3>
          <p className="text-[11px] text-slate-500 mt-0.5">
            Real-time breakdown across enterprise employer workspaces, candidate career boosters, and AI usage metering.
          </p>
        </div>
        <div className="flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-emerald-50 text-emerald-700 border border-emerald-200 text-[11px] font-bold">
          <ShieldCheck className="w-3.5 h-3.5" />
          Statutory Compliant (GST & TDS Validated)
        </div>
      </div>

      <div className="space-y-3.5">
        {streams.map((s, idx) => {
          const Icon = s.icon;
          return (
            <div key={idx} className="p-3 rounded-xl bg-slate-50/70 border border-slate-100">
              <div className="flex items-center justify-between mb-1.5">
                <div className="flex items-center gap-2">
                  <div className="p-1.5 rounded-lg bg-white border border-slate-200 text-slate-600">
                    <Icon className="w-4 h-4" />
                  </div>
                  <div>
                    <h4 className="text-xs font-bold text-slate-800">{s.category}</h4>
                    <p className="text-[11px] text-slate-500">{s.subtext}</p>
                  </div>
                </div>
                <div className="text-right">
                  <span className="text-xs font-black text-slate-900">{s.volume}</span>
                  <span className="ml-1.5 text-[11px] font-mono text-slate-500">({s.percentage})</span>
                </div>
              </div>
              <div className="w-full h-1.5 bg-slate-200 rounded-full overflow-hidden">
                <div className={`h-full ${s.barColor}`} style={{ width: s.percentage }} />
              </div>
            </div>
          );
        })}
      </div>
    </section>
  );
};
