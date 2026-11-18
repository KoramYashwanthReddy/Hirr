import React from 'react';
import { ShieldCheck, CheckCircle2, Clock } from 'lucide-react';

export const VerificationOverviewMilestonesCard: React.FC = () => {
  return (
    <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs h-full flex flex-col justify-between space-y-4">
      <div className="space-y-4">
        <div className="flex items-center justify-between border-b border-zinc-100 pb-3">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center shrink-0">
              <ShieldCheck size={16} />
            </div>
            <div>
              <h3 className="text-sm font-bold text-zinc-900 font-display">
                Review Milestones &amp; Audit SLA
              </h3>
              <p className="text-[11px] text-zinc-500">Super Admin evaluation progress</p>
            </div>
          </div>
          <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-zinc-100 text-zinc-700 border border-zinc-200 font-mono">
            SLA: &lt; 48 Hours
          </span>
        </div>

        <div className="space-y-2.5 text-xs">
          <div className="flex items-start gap-3 p-3 rounded-xl bg-emerald-50/60 border border-emerald-200">
            <CheckCircle2 size={16} className="text-emerald-600 shrink-0 mt-0.5" />
            <div>
              <strong className="block text-emerald-950 font-semibold text-xs">
                1. Corporate Work Email &amp; Admin Identity
              </strong>
              <span className="text-[11px] text-emerald-800">
                Email OTP verified &bull; Administrator credentials provisioned.
              </span>
            </div>
          </div>

          <div className="flex items-start gap-3 p-3 rounded-xl bg-blue-50/80 border border-blue-200">
            <Clock size={16} className="text-blue-600 shrink-0 mt-0.5" />
            <div>
              <strong className="block text-blue-950 font-semibold text-xs">
                2. Legal Entity &amp; Domain Documentation
              </strong>
              <span className="text-[11px] text-blue-800">
                Under active review by HirrApp Trust &amp; Compliance Officers.
              </span>
            </div>
          </div>

          <div className="flex items-start gap-3 p-3 rounded-xl bg-zinc-50 border border-zinc-200 opacity-60">
            <span className="w-4 h-4 rounded-full bg-zinc-200 text-zinc-500 flex items-center justify-center shrink-0 mt-0.5 text-[10px] font-bold">
              3
            </span>
            <div>
              <strong className="block text-zinc-700 font-semibold text-xs">
                3. Full Recruitment Workspace Unlock
              </strong>
              <span className="text-[11px] text-zinc-500">
                Job publishing, candidate pipeline, and search telemetry activated.
              </span>
            </div>
          </div>
        </div>
      </div>

      <div className="pt-2 text-[11px] text-zinc-500 flex items-center justify-between border-t border-zinc-100">
        <span>Estimated Decision: Within 48 hours</span>
        <span className="text-emerald-600 font-semibold flex items-center gap-1">
          <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" />
          On Track
        </span>
      </div>
    </div>
  );
};
