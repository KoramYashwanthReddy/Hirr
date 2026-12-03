import React from 'react';
import {
  Shield,
  CheckCircle2,
  Clock,
  MapPin,
  Briefcase,
  RefreshCw,
  Pencil,
} from 'lucide-react';
import { AdminProfileData } from '../../types/system-admin-profile.types';

export interface AdminProfileHeaderProps {
  profile: AdminProfileData | null;
  isLoading: boolean;
  onRefresh: () => void;
  onOpenEditModal: () => void;
}

export const AdminProfileHeader: React.FC<AdminProfileHeaderProps> = ({
  profile,
  isLoading,
  onRefresh,
  onOpenEditModal,
}) => {
  const name = profile?.name || 'Platform Administrator';
  const initials = name
    .split(' ')
    .filter(Boolean)
    .map((p: string) => p[0])
    .join('')
    .slice(0, 2)
    .toUpperCase() || 'AD';

  return (
    <div className="relative overflow-hidden rounded-3xl bg-white border border-slate-200/90 shadow-xs p-6 md:p-8 mb-6">
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-6">
        {/* Left: Avatar & Identity Details */}
        <div className="flex items-start md:items-center gap-5">
          <div className="relative shrink-0">
            <div className="w-20 h-20 md:w-24 md:h-24 rounded-2xl bg-gradient-to-br from-blue-600 to-indigo-700 text-white font-display font-black text-2xl md:text-3xl flex items-center justify-center shadow-lg shadow-blue-600/20 border-2 border-white select-none">
              {initials}
            </div>
            <div
              title="Super Administrator Verified"
              className="absolute -bottom-1 -right-1 w-6 h-6 rounded-full bg-emerald-500 border-2 border-white flex items-center justify-center text-white"
            >
              <CheckCircle2 className="w-3.5 h-3.5" />
            </div>
          </div>

          <div className="space-y-1.5 min-w-0">
            <div className="flex flex-wrap items-center gap-2.5">
              <h1 className="text-xl md:text-2xl font-bold font-display text-slate-900 tracking-tight">
                {name}
              </h1>
              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-mono font-bold bg-blue-50 text-blue-700 border border-blue-200/80">
                <Shield className="w-3 h-3 text-blue-600" />
                {profile?.role || 'SUPER_ADMIN'} • Root
              </span>
              <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-mono font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse" />
                Active Operator
              </span>
            </div>

            <p className="text-xs text-slate-600 font-medium">
              {profile?.email || 'admin@hyrrapp.com'}
            </p>

            <div className="flex flex-wrap items-center gap-y-1 gap-x-4 pt-1 text-xs text-slate-500">
              <span className="flex items-center gap-1.5">
                <Briefcase className="w-3.5 h-3.5 text-slate-400" />
                {profile?.title || 'System Administration'}
              </span>
              <span className="flex items-center gap-1.5">
                <MapPin className="w-3.5 h-3.5 text-slate-400" />
                {profile?.workLocation || 'Primary Gateway Node'}
              </span>
              {profile?.timezone && (
                <span className="flex items-center gap-1.5 font-mono text-[11px]">
                  <Clock className="w-3.5 h-3.5 text-slate-400" />
                  {profile.timezone}
                </span>
              )}
            </div>
          </div>
        </div>

        {/* Right: Actions */}
        <div className="flex items-center gap-2.5 shrink-0 self-end md:self-center">
          <button
            type="button"
            onClick={onOpenEditModal}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold shadow-xs shadow-blue-600/20 transition-colors cursor-pointer"
          >
            <Pencil className="w-3.5 h-3.5" />
            <span>Edit Profile</span>
          </button>
          <button
            type="button"
            onClick={onRefresh}
            disabled={isLoading}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 text-xs font-semibold shadow-2xs transition-colors cursor-pointer disabled:opacity-60"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin text-blue-600' : 'text-slate-400'}`} />
            <span>Sync</span>
          </button>
        </div>
      </div>
    </div>
  );
};
