import React from 'react';
import {
  Mail, Phone, Building2, MapPin, Globe, Shield, ShieldCheck,
  Calendar, Clock, CheckCircle2, AlertCircle, Fingerprint, Activity,
  User, UserCheck, Briefcase, FileText, Lock, Sparkles
} from 'lucide-react';
import { UserDetailData } from '../../../types/system-admin.types';

export interface UserDetailProfileTabProps {
  detail: UserDetailData;
}

export const UserDetailProfileTab: React.FC<UserDetailProfileTabProps> = ({ detail }) => {
  const locationString = [detail.city, detail.state, detail.country].filter(Boolean).join(', ') || detail.address;
  const fullName = detail.name || [detail.firstName, detail.lastName].filter(Boolean).join(' ') || 'Platform User';

  return (
    <div className="space-y-4">
      {/* 1. Primary Identity & Professional Overview */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {/* Identity & Contact Card */}
        <div className="bg-slate-50/80 rounded-2xl p-4 sm:p-5 border border-slate-200/80 space-y-3.5 shadow-2xs">
          <div className="flex items-center gap-2 text-xs font-bold text-slate-800 uppercase tracking-wider">
            <Fingerprint className="w-4 h-4 text-blue-600 shrink-0" />
            <span>Identity &amp; Contact</span>
          </div>

          <div className="space-y-2.5 text-xs">
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Full Name</span>
              <span className="font-bold text-slate-900">{fullName}</span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">User Code</span>
              <span className="font-mono font-bold text-blue-600">{detail.userCode || `USR${detail.id}`}</span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60 items-center">
              <span className="text-slate-500 font-medium">Email Address</span>
              <span className="font-mono text-slate-800 truncate max-w-[220px]" title={detail.email}>
                {detail.email}
              </span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Phone Number</span>
              <span className="font-mono text-slate-800">{detail.phone || 'Not configured'}</span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Title / Headline</span>
              <span className="font-semibold text-slate-800 text-right truncate max-w-[220px]" title={detail.headline || detail.title}>
                {detail.headline || detail.title || 'Platform Member'}
              </span>
            </div>
            <div className="flex justify-between py-1">
              <span className="text-slate-500 font-medium">Global Role</span>
              <span className="font-mono font-bold px-2 py-0.5 rounded bg-blue-50 text-blue-700 border border-blue-200 text-[11px]">
                {detail.role}
              </span>
            </div>
          </div>
        </div>

        {/* Organization & Workplace Card */}
        <div className="bg-slate-50/80 rounded-2xl p-4 sm:p-5 border border-slate-200/80 space-y-3.5 shadow-2xs">
          <div className="flex items-center gap-2 text-xs font-bold text-slate-800 uppercase tracking-wider">
            <Building2 className="w-4 h-4 text-indigo-600 shrink-0" />
            <span>Organization &amp; Workplace</span>
          </div>

          <div className="space-y-2.5 text-xs">
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Company Workspace</span>
              <span className="font-bold text-slate-900 truncate max-w-[220px]">
                {detail.company || detail.companyName || 'None (Independent User)'}
              </span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Assigned Department</span>
              <span className="font-semibold text-slate-800">{detail.department || 'Unassigned'}</span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Work Location</span>
              <span className="text-slate-800 flex items-center gap-1">
                <MapPin className="w-3.5 h-3.5 text-slate-400" />
                <span>{detail.workLocation || locationString || 'Not specified'}</span>
              </span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Time Zone</span>
              <span className="text-slate-800 font-mono text-[11px]">{detail.timeZone || detail.timezone || 'Not specified'}</span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Employee Identifier</span>
              <span className="font-mono text-slate-700">{detail.employeeId || 'Not assigned'}</span>
            </div>
            <div className="flex justify-between py-1">
              <span className="text-slate-500 font-medium">Assigned Manager</span>
              <span className="font-medium text-slate-800">{detail.assignedManager || 'None'}</span>
            </div>
          </div>
        </div>
      </div>

      {/* 2. Professional Bio / About Summary (if provided) */}
      {detail.bio && (
        <div className="bg-white rounded-2xl p-4 sm:p-5 border border-slate-200/90 shadow-2xs space-y-2">
          <div className="flex items-center gap-2 text-xs font-bold text-slate-800 uppercase tracking-wider">
            <FileText className="w-4 h-4 text-slate-600" />
            <span>Biographical Overview</span>
          </div>
          <p className="text-xs text-slate-600 leading-relaxed whitespace-pre-line font-['DM_Sans']">
            {detail.bio}
          </p>
        </div>
      )}

      {/* 3. Account Lifecycle & Security Posture */}
      <div className="bg-white rounded-2xl p-4 sm:p-5 border border-slate-200/90 shadow-2xs space-y-3.5">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2 text-xs font-bold text-slate-800 uppercase tracking-wider">
            <Shield className="w-4 h-4 text-emerald-600" />
            <span>Account Lifecycle &amp; Security Posture</span>
          </div>
          <span className="text-[10px] font-mono px-2.5 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200 font-bold">
            RBAC Governed
          </span>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 pt-1">
          <div className="bg-slate-50 p-3 rounded-xl border border-slate-100">
            <div className="text-[10px] text-slate-500 font-medium">Account Type</div>
            <div className="text-xs font-bold text-slate-900 mt-0.5 truncate">{detail.accountType || `${detail.role} Account`}</div>
          </div>
          <div className="bg-slate-50 p-3 rounded-xl border border-slate-100">
            <div className="text-[10px] text-slate-500 font-medium">Account Sourcing</div>
            <div className="text-xs font-bold text-slate-900 mt-0.5 truncate">{detail.accountSource || 'Self Registration'}</div>
          </div>
          <div className="bg-slate-50 p-3 rounded-xl border border-slate-100">
            <div className="text-[10px] text-slate-500 font-medium">Total Platform Logins</div>
            <div className="text-xs font-bold text-blue-600 font-mono mt-0.5">
              {detail.loginCount !== undefined ? `${detail.loginCount} sessions` : '0 sessions'}
            </div>
          </div>
          <div className="bg-slate-50 p-3 rounded-xl border border-slate-100">
            <div className="text-[10px] text-slate-500 font-medium">MFA / 2FA Security</div>
            <div className="text-xs font-bold text-emerald-700 mt-0.5 flex items-center gap-1">
              <ShieldCheck className="w-3.5 h-3.5" />
              <span>{detail.twoFactorEnabled ? 'Active (Enabled)' : 'Disabled'}</span>
            </div>
          </div>
        </div>

        {/* Timestamps & Audit Telemetry */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-2 text-[11px] font-mono text-slate-500 border-t border-slate-100">
          <div>
            Registered: <span className="text-slate-800 font-semibold">{detail.createdAt ? String(detail.createdAt).replace('T', ' ').slice(0, 19) : 'N/A'}</span>
          </div>
          <div>
            Last Updated: <span className="text-slate-800 font-semibold">{detail.updatedAt ? String(detail.updatedAt).replace('T', ' ').slice(0, 19) : 'N/A'}</span>
          </div>
          <div>
            Last Session: <span className="text-slate-800 font-semibold">{detail.lastLogin ? String(detail.lastLogin).replace('T', ' ').slice(0, 19) : 'Active'}</span>
          </div>
        </div>

        {/* Administrative Notes (if any recorded) */}
        {detail.notes && (
          <div className="mt-3 p-3 bg-amber-50/70 border border-amber-200 rounded-xl text-xs text-amber-900">
            <span className="font-bold">Administrative Note: </span>
            <span>{detail.notes}</span>
          </div>
        )}
      </div>
    </div>
  );
};
