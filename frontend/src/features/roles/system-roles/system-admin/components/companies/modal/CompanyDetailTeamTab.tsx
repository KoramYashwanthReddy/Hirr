import React from 'react';
import { Users, Mail, Phone, Shield, Calendar, Clock } from 'lucide-react';
import { CompanyTeamMemberItem } from '../../../types/system-admin.types';

export interface CompanyDetailTeamTabProps {
  team: CompanyTeamMemberItem[];
}

export const CompanyDetailTeamTab: React.FC<CompanyDetailTeamTabProps> = ({ team }) => {
  if (team.length === 0) {
    return (
      <div className="py-12 text-center text-xs text-slate-400 bg-slate-50/50 rounded-2xl border border-dashed border-slate-200">
        <Users className="w-8 h-8 mx-auto mb-2 text-slate-300" />
        <p className="font-semibold text-slate-600">No team members registered yet</p>
        <p className="text-[11px] text-slate-400 mt-0.5">Workspace has no invitations or members attached.</p>
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center justify-between text-xs text-slate-500 font-semibold px-1">
        <span>Team Roster ({team.length} members)</span>
        <span className="font-mono text-[11px]">Multi-Tenant Workspace RBAC</span>
      </div>

      <div className="space-y-2.5">
        {team.map((member) => {
          const initials = (member.name || 'Member')
            .split(' ')
            .map((n) => n[0])
            .join('')
            .slice(0, 2)
            .toUpperCase();

          return (
            <div
              key={member.id}
              className="p-3.5 rounded-2xl border border-slate-200/90 bg-white hover:border-blue-300 transition-all shadow-2xs flex flex-col sm:flex-row sm:items-center justify-between gap-3"
            >
              <div className="flex items-center gap-3 min-w-0">
                <div className="w-9 h-9 rounded-xl bg-blue-50 text-blue-700 font-bold text-xs flex items-center justify-center shrink-0 border border-blue-200">
                  {initials}
                </div>
                <div className="min-w-0">
                  <div className="flex items-center gap-2">
                    <span className="font-bold text-slate-900 text-xs truncate">{member.name}</span>
                    <span className={`px-2 py-0.5 rounded text-[10px] font-bold border ${
                      member.rolePill || 'bg-slate-100 text-slate-700 border-slate-200'
                    }`}>
                      {member.roleTitle || 'MEMBER'}
                    </span>
                  </div>
                  <div className="flex items-center gap-3 text-[11px] font-mono text-slate-500 mt-1">
                    <span className="flex items-center gap-1 truncate">
                      <Mail className="w-3 h-3 text-slate-400 shrink-0" />
                      <span className="truncate">{member.email}</span>
                    </span>
                    {member.phone && (
                      <span className="hidden sm:flex items-center gap-1 shrink-0">
                        <Phone className="w-3 h-3 text-slate-400" />
                        <span>{member.phone}</span>
                      </span>
                    )}
                  </div>
                </div>
              </div>

              <div className="flex items-center gap-3 self-end sm:self-auto text-xs shrink-0 font-mono text-[11px]">
                {member.department && (
                  <span className="text-slate-500 hidden md:inline">{member.department}</span>
                )}
                {member.joinedDate && (
                  <span className="text-slate-400 flex items-center gap-1">
                    <Calendar className="w-3 h-3" />
                    <span>{member.joinedDate}</span>
                  </span>
                )}
                <span className={`px-2 py-0.5 rounded text-[10px] font-bold border ${
                  member.status === 'ACTIVE'
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : 'bg-amber-50 text-amber-700 border-amber-200'
                }`}>
                  {member.status || 'ACTIVE'}
                </span>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
