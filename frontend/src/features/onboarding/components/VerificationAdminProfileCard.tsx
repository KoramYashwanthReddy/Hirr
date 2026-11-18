import React from 'react';
import { User, ShieldCheck, Mail, Phone, KeyRound, CheckCircle2 } from 'lucide-react';

interface AdminCardProps {
  adminName: string;
  adminEmail: string;
  adminPhone: string;
}

export const VerificationAdminProfileCard: React.FC<AdminCardProps> = ({
  adminName,
  adminEmail,
  adminPhone,
}) => {
  return (
    <div className="bg-white rounded-2xl border border-zinc-200 p-5 sm:p-6 shadow-xs h-full flex flex-col justify-between space-y-4">
      <div className="space-y-4">
        <div className="flex items-center justify-between border-b border-zinc-100 pb-3">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 border border-blue-100 flex items-center justify-center shrink-0">
              <User size={16} />
            </div>
            <div>
              <h3 className="text-sm font-bold text-zinc-900 font-display">
                Primary Workspace Administrator
              </h3>
              <p className="text-[11px] text-zinc-500">Authorized corporate representative</p>
            </div>
          </div>
          <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200 uppercase tracking-wide flex items-center gap-1">
            <CheckCircle2 size={11} className="text-emerald-600" />
            <span>Email Verified</span>
          </span>
        </div>

        <dl className="grid grid-cols-1 sm:grid-cols-2 gap-y-3.5 gap-x-6 text-xs">
          <div className="min-w-0">
            <dt className="text-zinc-500 text-[11px] font-medium">Administrator Name</dt>
            <dd className="font-bold text-zinc-950 text-sm mt-0.5">{adminName}</dd>
          </div>

          <div className="min-w-0">
            <dt className="text-zinc-500 text-[11px] font-medium">Platform Authority</dt>
            <dd className="font-semibold text-blue-700 text-xs mt-0.5 inline-flex items-center gap-1 bg-blue-50 px-2 py-0.5 rounded-md border border-blue-100">
              <KeyRound size={11} className="text-blue-600" />
              <span>Company Owner &bull; Master Admin</span>
            </dd>
          </div>

          <div className="min-w-0 sm:col-span-2">
            <dt className="text-zinc-500 text-[11px] font-medium">Corporate Work Email</dt>
            <dd className="font-semibold text-zinc-900 font-mono text-xs mt-0.5 break-all flex items-center gap-1.5">
              <Mail size={12} className="text-zinc-400 shrink-0" />
              <span>{adminEmail}</span>
            </dd>
          </div>

          <div className="min-w-0 sm:col-span-2">
            <dt className="text-zinc-500 text-[11px] font-medium">Contact Phone</dt>
            <dd className="font-semibold text-zinc-800 text-xs mt-0.5 flex items-center gap-1.5">
              <Phone size={12} className="text-zinc-400 shrink-0" />
              <span>{adminPhone}</span>
            </dd>
          </div>
        </dl>
      </div>

      <div className="pt-3 border-t border-zinc-100 flex items-center justify-between text-[11px] text-zinc-600 bg-zinc-50/60 p-2.5 rounded-xl border border-zinc-100">
        <span className="flex items-center gap-1.5 font-medium">
          <ShieldCheck size={14} className="text-emerald-600 shrink-0" />
          <span>Two-Factor Authentication: Enabled &amp; Active</span>
        </span>
        <span className="text-[10px] text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded border border-emerald-200 font-bold">
          Protected
        </span>
      </div>
    </div>
  );
};
