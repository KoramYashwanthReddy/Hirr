import React from 'react';
import { Sliders, Building2, Layers } from 'lucide-react';
import { TenantQuotaItem } from '../../types/system-admin-billing.types';

interface Props {
  quotas: TenantQuotaItem[];
  onOpenAdjust: (item: TenantQuotaItem) => void;
}

export const TenantQuotasTable: React.FC<Props> = ({ quotas, onOpenAdjust }) => {
  if (quotas.length === 0) {
    return (
      <div className="p-12 text-center bg-white rounded-2xl border border-slate-200/80">
        <Layers className="w-10 h-10 text-slate-300 mx-auto mb-2" />
        <h3 className="text-sm font-bold text-slate-800">No Tenant Quotas Recorded</h3>
        <p className="text-xs text-slate-500 mt-1">No corporate tenant quota records match the filter criteria.</p>
      </div>
    );
  }

  return (
    <div className="overflow-hidden bg-white rounded-2xl border border-slate-200/80 shadow-xs">
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-slate-200/70 bg-slate-50/70 text-[10px] font-mono uppercase tracking-wider text-slate-400 font-bold">
              <th className="py-3 px-4">Employer Tenant</th>
              <th className="py-3 px-4">Subscribed Tier</th>
              <th className="py-3 px-4">Job Requisitions</th>
              <th className="py-3 px-4">Recruiter Seats</th>
              <th className="py-3 px-4">Resume Views</th>
              <th className="py-3 px-4 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 text-xs">
            {quotas.map((q) => {
              const jobPct = q.unlimitedJobs ? 0 : Math.min(100, Math.round((q.activeJobsUsed / q.activeJobsLimit) * 100));
              const seatPct = q.unlimitedSeats ? 0 : Math.min(100, Math.round((q.recruiterSeatsUsed / q.recruiterSeatsLimit) * 100));
              return (
                <tr key={q.companyId} className="hover:bg-blue-50/30 transition-colors">
                  <td className="py-3 px-4">
                    <div className="flex items-center gap-2">
                      <div className="p-1.5 rounded-lg bg-blue-50 text-blue-600">
                        <Building2 className="w-4 h-4" />
                      </div>
                      <div>
                        <p className="font-bold text-slate-900">{q.companyName}</p>
                        <p className="text-[10px] font-mono text-slate-400">ID #{q.companyId}</p>
                      </div>
                    </div>
                  </td>
                  <td className="py-3 px-4">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">
                      {q.planName}
                    </span>
                  </td>
                  <td className="py-3 px-4">
                    <div className="space-y-1">
                      <div className="flex justify-between text-[11px] font-medium">
                        <span>{q.activeJobsUsed} / {q.unlimitedJobs ? '∞' : q.activeJobsLimit}</span>
                        {!q.unlimitedJobs && <span className="text-slate-400">{jobPct}%</span>}
                      </div>
                      {!q.unlimitedJobs && (
                        <div className="w-24 h-1.5 bg-slate-100 rounded-full overflow-hidden">
                          <div className={`h-full ${jobPct > 85 ? 'bg-rose-500' : 'bg-blue-600'}`} style={{ width: `${jobPct}%` }} />
                        </div>
                      )}
                    </div>
                  </td>
                  <td className="py-3 px-4">
                    <div className="space-y-1">
                      <div className="flex justify-between text-[11px] font-medium">
                        <span>{q.recruiterSeatsUsed} / {q.unlimitedSeats ? '∞' : q.recruiterSeatsLimit}</span>
                        {!q.unlimitedSeats && <span className="text-slate-400">{seatPct}%</span>}
                      </div>
                      {!q.unlimitedSeats && (
                        <div className="w-20 h-1.5 bg-slate-100 rounded-full overflow-hidden">
                          <div className={`h-full ${seatPct > 85 ? 'bg-amber-500' : 'bg-emerald-500'}`} style={{ width: `${seatPct}%` }} />
                        </div>
                      )}
                    </div>
                  </td>
                  <td className="py-3 px-4 font-mono text-slate-700">
                    {q.resumeViewsUsed} / {q.unlimitedViews ? 'Unlimited' : q.resumeViewsLimit}
                  </td>
                  <td className="py-3 px-4 text-right">
                    <button
                      type="button"
                      onClick={() => onOpenAdjust(q)}
                      className="px-2.5 py-1.5 rounded-lg text-xs font-semibold text-blue-600 hover:bg-blue-50 border border-blue-200 cursor-pointer inline-flex items-center gap-1.5"
                    >
                      <Sliders className="w-3.5 h-3.5" />
                      Adjust
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </div>
  );
};
