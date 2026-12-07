import React from 'react';
import { Building2, CalendarClock, Mail, ShieldCheck, UserCheck } from 'lucide-react';
import { InvitationValidationData } from '../types/auth.types';

export interface InvitationSummaryCardProps {
  invitation: InvitationValidationData;
}

export const InvitationSummaryCard: React.FC<InvitationSummaryCardProps> = ({ invitation }) => {
  const companyName = invitation.companyName || 'Organization';
  const roleLabel = invitation.roleDisplayName || invitation.role || 'Team Member';
  const initial = companyName.charAt(0).toUpperCase();

  return (
    <div className="rounded-xl border border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#18181B] p-4 space-y-3">
      <div className="flex items-center gap-3">
        {invitation.companyLogoUrl ? (
          <img
            src={invitation.companyLogoUrl}
            alt={`${companyName} logo`}
            className="w-11 h-11 rounded-lg object-cover border border-[#E4E4E7] dark:border-[#27272A] bg-white"
          />
        ) : (
          <div className="w-11 h-11 rounded-lg bg-[#2563EB]/10 text-[#2563EB] flex items-center justify-center font-display font-bold text-lg border border-[#2563EB]/20">
            {initial}
          </div>
        )}
        <div className="min-w-0 flex-1">
          <div className="flex items-center gap-2 flex-wrap">
            <h2 className="font-display font-semibold text-base text-[#09090B] dark:text-[#FAFAFA] truncate">
              {companyName}
            </h2>
            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-medium bg-blue-50 text-[#2563EB] border border-blue-200 dark:bg-blue-950/40 dark:text-blue-300 dark:border-blue-900">
              <ShieldCheck className="w-3 h-3" />
              {roleLabel}
            </span>
          </div>
          {(invitation.companyIndustry || invitation.companyDomain) && (
            <p className="text-xs text-[#71717A] dark:text-[#A1A1AA] truncate mt-0.5">
              {[invitation.companyIndustry, invitation.companyDomain].filter(Boolean).join(' • ')}
            </p>
          )}
        </div>
      </div>

      <dl className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 pt-2 border-t border-[#E4E4E7] dark:border-[#27272A] text-xs">
        <div className="flex items-center gap-2 text-[#52525B] dark:text-[#A1A1AA]">
          <Mail className="w-3.5 h-3.5 text-[#71717A] shrink-0" />
          <dt className="sr-only">Invited email</dt>
          <dd className="truncate font-medium text-[#09090B] dark:text-[#FAFAFA]">{invitation.invitedEmail}</dd>
        </div>
        {invitation.department && (
          <div className="flex items-center gap-2 text-[#52525B] dark:text-[#A1A1AA]">
            <Building2 className="w-3.5 h-3.5 text-[#71717A] shrink-0" />
            <dt className="sr-only">Department</dt>
            <dd className="truncate">Dept: {invitation.department}</dd>
          </div>
        )}
        {invitation.invitedByName && (
          <div className="flex items-center gap-2 text-[#52525B] dark:text-[#A1A1AA]">
            <UserCheck className="w-3.5 h-3.5 text-[#71717A] shrink-0" />
            <dt className="sr-only">Invited by</dt>
            <dd className="truncate">Invited by {invitation.invitedByName}</dd>
          </div>
        )}
        {invitation.expiresAtFormatted && (
          <div className="flex items-center gap-2 text-[#52525B] dark:text-[#A1A1AA]">
            <CalendarClock className="w-3.5 h-3.5 text-[#71717A] shrink-0" />
            <dt className="sr-only">Expires on</dt>
            <dd className="truncate">Expires {invitation.expiresAtFormatted}</dd>
          </div>
        )}
      </dl>
    </div>
  );
};
