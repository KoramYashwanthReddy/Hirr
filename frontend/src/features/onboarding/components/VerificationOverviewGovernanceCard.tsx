import React from 'react';
import { Users, BadgeCheck, FileText } from 'lucide-react';

interface GovernanceCardProps {
  teamInvitesCount: number;
}

export const VerificationOverviewGovernanceCard: React.FC<GovernanceCardProps> = ({ teamInvitesCount }) => {
  return (
    <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs h-full flex flex-col justify-between space-y-4">
      <div className="space-y-4">
        <div className="flex items-center justify-between border-b border-zinc-100 pb-3">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center shrink-0">
              <Users size={16} />
            </div>
            <div>
              <h3 className="text-sm font-bold text-zinc-900 font-display">
                Governance &amp; Workspace Seats
              </h3>
              <p className="text-[11px] text-zinc-500">Initial user allocations &amp; statutory policy</p>
            </div>
          </div>
          <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200 font-mono">
            {teamInvitesCount} Seat Queued
          </span>
        </div>

        <div className="space-y-3 text-xs">
          <div className="p-3 rounded-xl bg-zinc-50 border border-zinc-200 flex items-center justify-between">
            <div>
              <span className="font-semibold text-zinc-900 block text-xs">Initial Recruiter / Admin Invites</span>
              <span className="text-[11px] text-zinc-500">Invitations will dispatch automatically upon verification clearance.</span>
            </div>
            <span className="font-mono font-bold text-zinc-900 bg-white px-2.5 py-1 rounded-md border border-zinc-200 shrink-0">
              {teamInvitesCount} Seat
            </span>
          </div>

          <div className="p-3 rounded-xl bg-emerald-50/50 border border-emerald-200 flex items-start gap-2.5">
            <BadgeCheck size={16} className="text-emerald-600 shrink-0 mt-0.5" />
            <div className="text-[11px] text-emerald-900 leading-relaxed">
              <strong>Master Subscription Terms &amp; Privacy Policy:</strong>
              <span className="block text-emerald-800 mt-0.5">Accepted and cryptographically timestamped upon registration submission.</span>
            </div>
          </div>

          <div className="p-3 rounded-xl bg-zinc-50 border border-zinc-200 flex items-start gap-2.5">
            <FileText size={16} className="text-zinc-600 shrink-0 mt-0.5" />
            <div className="text-[11px] text-zinc-700 leading-relaxed">
              <strong>Statutory Compliance Jurisdiction:</strong>
              <span className="block text-zinc-500 mt-0.5">Corporate Affairs &amp; GSTIN Verification adhering to Indian and International compliance standards.</span>
            </div>
          </div>
        </div>
      </div>

      <div className="pt-2 text-[11px] text-zinc-400 font-mono text-right border-t border-zinc-100">
        SOC 2 Type II Audited Tenant
      </div>
    </div>
  );
};
