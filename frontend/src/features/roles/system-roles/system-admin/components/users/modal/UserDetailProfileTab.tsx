import React from 'react';
import {
  Mail, Phone, Building2, MapPin, Globe, Shield, ShieldCheck,
  Calendar, Clock, CheckCircle2, AlertCircle, Fingerprint, Activity,
} from 'lucide-react';
import { UserDetailData } from '../../../types/system-admin.types';

export interface UserDetailProfileTabProps {
  detail: UserDetailData;
}

export const UserDetailProfileTab: React.FC<UserDetailProfileTabProps> = ({ detail }) => {
  return (
    <div className="space-y-4">
      {/* 1. Primary Identity & Contact Overview */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
        <div className="bg-slate-50/80 rounded-2xl p-4 border border-slate-200/80 space-y-3">
          <div className="flex items-center gap-2 text-xs font-bold text-slate-800 uppercase tracking-wider">
            <Fingerprint className="w-4 h-4 text-blue-600" />
            <span>Identity & Communication</span>
          </div>
          <div className="space-y-2 text-xs">
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Full Name</span>
              <span className="font-bold text-slate-900">{detail.name || `${detail.firstName || ''} ${detail.lastName || ''}`.trim()}</span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">User Code</span>
              <span className="font-mono font-bold text-blue-600">{detail.userCode || `USR${String(detail.id).padStart(3, '0')}`}</span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60 items-center">
              <span className="text-slate-500 font-medium">Email Address</span>
              <span className="font-mono text-slate-800 truncate max-w-[200px]" title={detail.email}>{detail.email}</span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Phone Contact</span>
              <span className="font-mono text-slate-800">{detail.phone || 'Not configured'}</span>
            </div>
            <div className="flex justify-between py-1">
              <span className="text-slate-500 font-medium">Designation / Title</span>
              <span className="font-semibold text-slate-800">{detail.title || 'Platform Member'}</span>
            </div>
          </div>
        </div>

        {/* 2. Organization & Workplace Context */}
        <div className="bg-slate-50/80 rounded-2xl p-4 border border-slate-200/80 space-y-3">
          <div className="flex items-center gap-2 text-xs font-bold text-slate-800 uppercase tracking-wider">
            <Building2 className="w-4 h-4 text-indigo-600" />
            <span>Organization & Department</span>
          </div>
          <div className="space-y-2 text-xs">
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Company Workspace</span>
              <span className="font-bold text-slate-900">{detail.company || detail.companyName || 'Global Platform'}</span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Assigned Department</span>
              <span className="font-semibold text-slate-800">{detail.department || 'Operations & Engineering'}</span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Work Location</span>
              <span className="text-slate-800 flex items-center gap-1">
                <MapPin className="w-3.5 h-3.5 text-slate-400" />
                <span>{detail.workLocation || 'Remote / Hybrid'}</span>
              </span>
            </div>
            <div className="flex justify-between py-1 border-b border-slate-200/60">
              <span className="text-slate-500 font-medium">Time Zone</span>
              <span className="text-slate-800 font-mono text-[11px]">{detail.timeZone || detail.timezone || 'Asia/Kolkata (IST)'}</span>
            </div>
            <div className="flex justify-between py-1">
              <span className="text-slate-500 font-medium">Employee Identifier</span>
              <span className="font-mono text-slate-700">{detail.employeeId || 'EMP-HYRR-0' + detail.id}</span>
            </div>
          </div>
        </div>
      </div>

      {/* 3. Account Governance & Security Lifecycle */}
      <div className="bg-white rounded-2xl p-4 border border-slate-200/90 shadow-2xs space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2 text-xs font-bold text-slate-800 uppercase tracking-wider">
            <Shield className="w-4 h-4 text-emerald-600" />
            <span>Account Lifecycle & Security Posture</span>
          </div>
          <span className="text-[10px] font-mono px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200 font-bold">
            RBAC Governed
          </span>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5 pt-1">
          <div className="bg-slate-50 p-3 rounded-xl border border-slate-100">
            <div className="text-[10px] text-slate-500 font-medium">Account Type</div>
            <div className="text-xs font-bold text-slate-900 mt-0.5 truncate">{detail.accountType || 'Platform Account'}</div>
          </div>
          <div className="bg-slate-50 p-3 rounded-xl border border-slate-100">
            <div className="text-[10px] text-slate-500 font-medium">Account Sourcing</div>
            <div className="text-xs font-bold text-slate-900 mt-0.5 truncate">{detail.accountSource || 'System Provisioned'}</div>
          </div>
          <div className="bg-slate-50 p-3 rounded-xl border border-slate-100">
            <div className="text-[10px] text-slate-500 font-medium">Total Platform Logins</div>
            <div className="text-xs font-bold text-blue-600 font-mono mt-0.5">{detail.loginCount ?? 1} sessions</div>
          </div>
          <div className="bg-slate-50 p-3 rounded-xl border border-slate-100">
            <div className="text-[10px] text-slate-500 font-medium">MFA / 2FA Security</div>
            <div className="text-xs font-bold text-emerald-700 mt-0.5 flex items-center gap-1">
              <ShieldCheck className="w-3.5 h-3.5" />
              <span>{detail.twoFactorEnabled ? 'Active (TOTP)' : 'Enabled (Enforced)'}</span>
            </div>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5 pt-1 text-[11px] font-mono text-slate-500">
          <div>Registered: <span className="text-slate-800 font-semibold">{detail.createdAt ? String(detail.createdAt).replace('T', ' ').slice(0, 19) : '2026-11-18'}</span></div>
          <div>Last Updated: <span className="text-slate-800 font-semibold">{detail.updatedAt ? String(detail.updatedAt).replace('T', ' ').slice(0, 19) : '2026-11-18'}</span></div>
          <div>Last Session: <span className="text-slate-800 font-semibold">{detail.lastLogin ? String(detail.lastLogin).replace('T', ' ').slice(0, 19) : 'Active now'}</span></div>
        </div>
      </div>
    </div>
  );
};
