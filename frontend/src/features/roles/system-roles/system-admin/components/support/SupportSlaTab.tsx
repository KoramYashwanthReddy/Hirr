import React from 'react';
import {
  Timer,
  CheckCircle2,
  Calendar,
  Building2,
  Clock,
  ShieldAlert,
} from 'lucide-react';
import { SlaPolicy } from '../../types/system-admin-support.types';

export interface SupportSlaTabProps {
  policies: SlaPolicy[];
}

export const SupportSlaTab: React.FC<SupportSlaTabProps> = ({ policies }) => {
  return (
    <div className="space-y-6">
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-xs">
        <h2 className="text-sm font-bold text-slate-900 flex items-center gap-2">
          <Timer className="w-4 h-4 text-blue-600" />
          <span>Enterprise Service Level Agreements (SLAs) Matrix</span>
        </h2>
        <p className="text-xs text-slate-500 mt-1">
          Target response and resolution clocks mapped to customer subscription tier. Automated breach detection triggers instant engineering escalation.
        </p>
      </div>

      {policies.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-12 text-center shadow-xs">
          <div className="w-12 h-12 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center mx-auto mb-3">
            <Timer className="w-6 h-6" />
          </div>
          <h3 className="text-sm font-bold text-slate-900">No Custom SLA Policies Configured</h3>
          <p className="text-xs text-slate-500 mt-1 max-w-md mx-auto">
            System defaults apply to all enterprise tenants according to their active subscription tier. Policies created in the backend SLA engine will display here.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
          {policies.map((p) => (
            <div
              key={p.id}
              className="bg-white rounded-2xl border border-slate-200 p-6 shadow-xs space-y-4 hover:border-slate-300 transition-all"
            >
              <div className="flex items-center justify-between pb-3.5 border-b border-slate-100">
                <div>
                  <span className="text-[10px] font-mono font-bold uppercase tracking-wider text-blue-600">
                    {p.tierName.replace('_', ' ')}
                  </span>
                  <h3 className="text-base font-bold text-slate-900">{p.name}</h3>
                </div>
                <div className="text-right">
                  <span className="inline-flex items-center gap-1 text-xs font-mono font-bold text-emerald-700 bg-emerald-50 px-2.5 py-1 rounded-full border border-emerald-200">
                    <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" />
                    <span>{p.complianceRate}% Met</span>
                  </span>
                </div>
              </div>

              <div className="grid grid-cols-3 gap-3 text-center">
                <div className="p-3 bg-rose-50/60 rounded-xl border border-rose-100">
                  <span className="text-[10px] font-bold text-rose-800 uppercase block mb-1">P1 Response</span>
                  <div className="text-sm font-bold font-mono text-rose-900">
                    {p.p1ResponseTimeMinutes} mins
                  </div>
                  <span className="text-[10px] text-rose-600">Resolve: {p.p1ResolveTimeMinutes}m</span>
                </div>

                <div className="p-3 bg-amber-50/60 rounded-xl border border-amber-100">
                  <span className="text-[10px] font-bold text-amber-800 uppercase block mb-1">P2 High</span>
                  <div className="text-sm font-bold font-mono text-amber-900">
                    {p.p2ResponseTimeMinutes} mins
                  </div>
                  <span className="text-[10px] text-amber-600">Resolve: {p.p2ResolveTimeMinutes / 60}h</span>
                </div>

                <div className="p-3 bg-blue-50/60 rounded-xl border border-blue-100">
                  <span className="text-[10px] font-bold text-blue-800 uppercase block mb-1">P3 Standard</span>
                  <div className="text-sm font-bold font-mono text-blue-900">
                    {p.p3ResponseTimeMinutes / 60} hrs
                  </div>
                  <span className="text-[10px] text-blue-600">Resolve: {p.p3ResolveTimeMinutes / 60}h</span>
                </div>
              </div>

              <div className="flex items-center justify-between text-xs text-slate-600 pt-2 border-t border-slate-100">
                <div className="flex items-center gap-1.5">
                  <Calendar className="w-3.5 h-3.5 text-slate-400" />
                  <span>Coverage: <strong className="text-slate-800">{p.businessHoursSchedule}</strong></span>
                </div>
                <div className="flex items-center gap-1.5">
                  <Building2 className="w-3.5 h-3.5 text-slate-400" />
                  <span><strong className="text-slate-800">{p.activeTenantsCount}</strong> Active Companies</span>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
