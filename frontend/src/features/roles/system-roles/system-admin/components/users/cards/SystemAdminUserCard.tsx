import React from 'react';
import {
  Mail,
  Calendar,
  Shield,
  Building2,
  ExternalLink,
  ShieldCheck,
  KeyRound,
  Activity,
} from 'lucide-react';
import { SystemAdminUserItem } from '../../../types/system-admin.types';

export interface SystemAdminUserCardProps {
  user: SystemAdminUserItem;
  roleBadge: string;
  statusBadge: React.ReactNode;
  onSelectUser?: (user: SystemAdminUserItem) => void;
}

export const SystemAdminUserCard: React.FC<SystemAdminUserCardProps> = ({
  user,
  roleBadge,
  statusBadge,
  onSelectUser,
}) => {
  const initials = user.name
    .split(' ')
    .map((n) => n[0])
    .join('')
    .slice(0, 2)
    .toUpperCase() || 'U';

  return (
    <div className="relative h-[155px] w-full group">
      <div
        onClick={() => onSelectUser?.(user)}
        className="absolute inset-x-0 top-0 bg-white rounded-2xl p-4 border border-slate-200/90 shadow-2xs min-h-[155px] flex flex-col justify-between transition-all duration-300 ease-[cubic-bezier(0.16,1,0.3,1)] group-hover:shadow-2xl group-hover:border-blue-400 group-hover:scale-[1.02] group-hover:z-30 group-hover:-translate-y-1.5 cursor-pointer"
      >
        {/* Top Content: Identity & Contact */}
        <div>
          <div className="flex items-start justify-between gap-2.5">
            <div className="flex items-center gap-3 min-w-0">
              <div className="w-10 h-10 rounded-xl bg-blue-600 text-white font-bold text-xs flex items-center justify-center shrink-0 shadow-xs">
                {initials}
              </div>
              <div className="min-w-0">
                <div className="font-bold text-slate-900 text-sm truncate leading-snug">{user.name}</div>
                <div className="text-[11px] font-mono text-slate-400">{user.userCode || `USR${user.id}`}</div>
              </div>
            </div>
            {statusBadge}
          </div>

          <div className="mt-2.5 flex items-center gap-1.5 text-slate-600 font-mono text-xs truncate">
            <Mail className="w-3.5 h-3.5 text-slate-400 shrink-0" />
            <span className="truncate">{user.email}</span>
          </div>
        </div>

        {/* Resting Bottom Bar: Role Badge & Registration Date */}
        <div className="pt-2.5 border-t border-slate-100 flex items-center justify-between gap-2">
          <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded text-xs font-bold border ${roleBadge}`}>
            <Shield className="w-3 h-3" />
            <span>{user.role}</span>
          </span>
          <span className="text-[11px] font-mono text-slate-400 flex items-center gap-1 shrink-0">
            <Calendar className="w-3 h-3 text-slate-400" />
            <span>{user.createdAt}</span>
          </span>
        </div>

        {/* Microsoft Store Style Smooth Hover Expansion: Shows Summary Info */}
        <div className="grid grid-rows-[0fr] group-hover:grid-rows-[1fr] transition-[grid-template-rows] duration-300 ease-[cubic-bezier(0.16,1,0.3,1)]">
          <div className="overflow-hidden">
            <div className="pt-3 opacity-0 -translate-y-2 group-hover:opacity-100 group-hover:translate-y-0 transition-all duration-300 ease-out delay-75 space-y-2.5">
              {/* Quick Info Grid */}
              <div className="grid grid-cols-2 gap-2 text-[11px] bg-slate-50 p-2.5 rounded-xl border border-slate-100">
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <Building2 className="w-3.5 h-3.5 text-slate-400 shrink-0" />
                  <span className="truncate font-medium">{user.company ? user.company : 'Independent'}</span>
                </div>
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <ShieldCheck className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
                  <span className="truncate font-medium">{user.status === 'ACTIVE' ? 'Verified Active' : user.status || 'Registered'}</span>
                </div>
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <KeyRound className="w-3.5 h-3.5 text-blue-600 shrink-0" />
                  <span className="truncate font-medium font-mono text-[10px]">{user.role}</span>
                </div>
                <div className="flex items-center gap-1.5 text-slate-600 truncate">
                  <Activity className="w-3.5 h-3.5 text-indigo-600 shrink-0" />
                  <span className="truncate font-medium">ID: #{user.id}</span>
                </div>
              </div>

              {/* Action Button: Opens the complete page on click */}
              <div className="flex items-center gap-2 pt-0.5">
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onSelectUser?.(user);
                  }}
                  className="flex-1 py-1.5 px-3 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs transition-colors cursor-pointer flex items-center justify-center gap-1.5 shadow-xs shadow-blue-600/20"
                >
                  <span>Open Full User Page</span>
                  <ExternalLink className="w-3 h-3" />
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
