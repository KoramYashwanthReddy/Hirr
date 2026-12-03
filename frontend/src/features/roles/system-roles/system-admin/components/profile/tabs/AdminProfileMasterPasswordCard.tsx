import React from 'react';
import { CheckCircle2, KeyRound, Lock } from 'lucide-react';

interface AdminProfileMasterPasswordCardProps {
  onOpenPasswordModal: () => void;
}

export const AdminProfileMasterPasswordCard: React.FC<AdminProfileMasterPasswordCardProps> = ({
  onOpenPasswordModal,
}) => (
  <div className="rounded-3xl border border-slate-200/90 bg-white p-6 md:p-8 shadow-xs hover:border-blue-200 transition-all duration-200">
    <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6 pb-4 border-b border-slate-100">
      <div className="flex items-center gap-3">
        <div className="p-2.5 rounded-2xl bg-blue-50 text-blue-600 border border-blue-200/80"><KeyRound className="w-5 h-5" /></div>
        <div>
          <h2 className="text-base font-bold font-display text-slate-900">Admin Authentication & Master Password</h2>
          <p className="text-xs text-slate-500">Update root credentials with immediate session token re-issuance.</p>
        </div>
      </div>
      <button type="button" onClick={onOpenPasswordModal} className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold shadow-xs shadow-blue-600/20 transition-colors cursor-pointer shrink-0">
        <Lock className="w-3.5 h-3.5" /><span>Change Password</span>
      </button>
    </div>
    <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
      <SecurityFact title="Encrypted Master Hash">Credentials protected via salted BCrypt hashing and validated on every privileged API request.</SecurityFact>
      <SecurityFact title="Automatic Session Rotation">Updating your password immediately invalidates stale authentication tokens across nodes.</SecurityFact>
    </div>
  </div>
);

const SecurityFact: React.FC<{ title: string; children: React.ReactNode }> = ({ title, children }) => (
  <div className="p-4 bg-slate-50/80 rounded-2xl border border-slate-200/60 flex items-start gap-3">
    <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
    <div className="space-y-1">
      <div className="text-xs font-bold text-slate-900">{title}</div>
      <div className="text-[11px] text-slate-500">{children}</div>
    </div>
  </div>
);

