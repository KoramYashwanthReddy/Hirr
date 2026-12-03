import React from 'react';
import {
  Pencil,
  Mail,
  Phone,
  Building,
  MapPin,
  Clock,
  IdCard,
  CheckCircle2,
  Shield,
  Briefcase,
  User,
} from 'lucide-react';
import { AdminProfileData } from '../../../types/system-admin-profile.types';

export interface AdminProfileOverviewTabProps {
  profile: AdminProfileData | null;
  onOpenEditModal: () => void;
}

export const AdminProfileOverviewTab: React.FC<AdminProfileOverviewTabProps> = ({
  profile,
  onOpenEditModal,
}) => {
  const renderValue = (val: string | undefined | null) => {
    if (!val || !val.trim()) {
      return <span className="text-slate-400 italic font-normal text-xs">Not specified</span>;
    }
    return <span className="text-slate-900 font-medium text-xs">{val}</span>;
  };

  return (
    <div className="space-y-6">
      {/* 1. Identity & System Designation */}
      <div className="group rounded-3xl border border-slate-200/90 bg-white p-6 md:p-8 shadow-xs hover:border-blue-200 transition-all duration-200">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6 pb-4 border-b border-slate-100">
          <div>
            <div className="flex items-center gap-2">
              <div className="p-2 rounded-xl bg-blue-50 text-blue-600 border border-blue-200/80">
                <User className="w-4 h-4" />
              </div>
              <h2 className="text-base font-bold font-display text-slate-900">
                Administrator Identity & Platform Designation
              </h2>
            </div>
            <p className="text-xs text-slate-500 mt-1">
              Authoritative identity metadata registered across all multi-tenant cluster nodes.
            </p>
          </div>

          <button
            type="button"
            onClick={onOpenEditModal}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-50 hover:bg-blue-600 text-blue-700 hover:text-white border border-blue-200/90 hover:border-transparent text-xs font-semibold shadow-2xs hover:shadow-md hover:shadow-blue-600/20 transition-all duration-200 cursor-pointer shrink-0"
          >
            <Pencil className="w-3.5 h-3.5" />
            <span>Edit Profile</span>
          </button>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-6">
          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider block">
              Display Name
            </span>
            {renderValue(profile?.name)}
          </div>

          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider block">
              Root Admin Email
            </span>
            <div className="flex items-center gap-1.5 flex-wrap">
              <Mail className="w-3.5 h-3.5 text-slate-400 shrink-0" />
              <span className="text-slate-900 font-mono font-medium text-xs">
                {profile?.email || 'Not specified'}
              </span>
              {profile?.email && (
                <span className="inline-flex items-center gap-1 text-[10px] font-mono font-bold text-emerald-700 bg-emerald-50 px-1.5 py-0.2 rounded border border-emerald-200">
                  <CheckCircle2 className="w-2.5 h-2.5" />
                  Verified
                </span>
              )}
            </div>
          </div>

          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider block">
              Platform Role
            </span>
            <div className="flex items-center gap-1.5">
              <Shield className="w-3.5 h-3.5 text-blue-600" />
              <span className="text-xs font-mono font-bold text-blue-700 bg-blue-50 px-2 py-0.5 rounded border border-blue-200">
                {profile?.role || 'SUPER_ADMIN'} • Root
              </span>
            </div>
          </div>

          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider block">
              First Name
            </span>
            {renderValue(profile?.firstName)}
          </div>

          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider block">
              Last Name
            </span>
            {renderValue(profile?.lastName)}
          </div>

          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider block">
              Cluster Status
            </span>
            <span className="inline-flex items-center gap-1.5 text-xs font-medium text-emerald-700">
              <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse" />
              Active Operator
            </span>
          </div>
        </div>
      </div>

      {/* 2. Organizational & Regional Attributes */}
      <div className="group rounded-3xl border border-slate-200/90 bg-white p-6 md:p-8 shadow-xs hover:border-blue-200 transition-all duration-200">
        <div className="flex items-center justify-between gap-4 mb-6 pb-4 border-b border-slate-100">
          <div>
            <div className="flex items-center gap-2">
              <div className="p-2 rounded-xl bg-indigo-50 text-indigo-600 border border-indigo-200/80">
                <Briefcase className="w-4 h-4" />
              </div>
              <h3 className="text-base font-bold font-display text-slate-900">
                Organizational & Operational Scope
              </h3>
            </div>
            <p className="text-xs text-slate-500 mt-1">
              Enterprise department, workplace coordinates, and administrative routing identifiers.
            </p>
          </div>

          <button
            type="button"
            onClick={onOpenEditModal}
            className="p-2 rounded-xl text-slate-400 hover:text-blue-600 hover:bg-blue-50 transition-colors cursor-pointer"
            title="Edit operational details"
          >
            <Pencil className="w-4 h-4" />
          </button>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-6">
          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
              <Briefcase className="w-3.5 h-3.5 text-slate-400" />
              Official Title
            </span>
            {renderValue(profile?.title)}
          </div>

          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
              <Building className="w-3.5 h-3.5 text-slate-400" />
              Department
            </span>
            {renderValue(profile?.department)}
          </div>

          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
              <Phone className="w-3.5 h-3.5 text-slate-400" />
              Secure Contact Phone
            </span>
            {renderValue(profile?.phone)}
          </div>

          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
              <MapPin className="w-3.5 h-3.5 text-slate-400" />
              Work Location & Region
            </span>
            {renderValue(profile?.workLocation)}
          </div>

          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
              <Clock className="w-3.5 h-3.5 text-slate-400" />
              Admin Timezone
            </span>
            {renderValue(profile?.timezone)}
          </div>

          <div className="space-y-1">
            <span className="text-[11px] font-semibold text-slate-500 uppercase tracking-wider flex items-center gap-1.5">
              <IdCard className="w-3.5 h-3.5 text-slate-400" />
              Employee / Operator ID
            </span>
            {profile?.employeeId ? (
              <span className="font-mono text-xs font-semibold text-slate-800 bg-slate-100 px-2 py-0.5 rounded">
                {profile.employeeId}
              </span>
            ) : (
              renderValue(null)
            )}
          </div>
        </div>
      </div>

      {/* 3. Operator Bio & Scope of Authority */}
      <div className="group rounded-3xl border border-slate-200/90 bg-white p-6 md:p-8 shadow-xs hover:border-blue-200 transition-all duration-200">
        <div className="flex items-center justify-between gap-4 mb-3 pb-3 border-b border-slate-100">
          <h3 className="text-base font-bold font-display text-slate-900">
            Operator Bio & Scope of Authority
          </h3>
          <button
            type="button"
            onClick={onOpenEditModal}
            className="p-1.5 rounded-xl text-slate-400 hover:text-blue-600 hover:bg-blue-50 transition-colors cursor-pointer"
            title="Edit bio"
          >
            <Pencil className="w-3.5 h-3.5" />
          </button>
        </div>
        <div className="text-xs text-slate-600 leading-relaxed bg-slate-50/70 rounded-2xl p-4 border border-slate-100">
          {profile?.bio && profile.bio.trim() ? (
            <p className="whitespace-pre-line">{profile.bio}</p>
          ) : (
            <p className="text-slate-400 italic">
              No administrator biography provided yet. Click "Edit Profile" to specify your operational scope and authority.
            </p>
          )}
        </div>
      </div>
    </div>
  );
};
