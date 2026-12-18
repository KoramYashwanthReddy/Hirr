import React, { useState } from 'react';
import { ShieldCheck, Smartphone } from 'lucide-react';
import { AdminProfileMasterPasswordCard } from './AdminProfileMasterPasswordCard';
import { TwoFactorStatusData } from '../../../types/system-admin-profile.types';
import { AuthenticatorManagementPanel } from './AuthenticatorManagementPanel';

export interface AdminProfileSecurityTabProps {
  twoFactor: TwoFactorStatusData | null;
  onOpenPasswordModal: () => void;
  onStart2FAEnrollment: (currentPassword: string) => Promise<boolean>;
  onConfirm2FAEnrollment: (code: string) => Promise<boolean>;
  onDisable2FA: (currentPassword: string) => Promise<boolean>;
}

export const AdminProfileSecurityTab: React.FC<AdminProfileSecurityTabProps> = ({
  twoFactor,
  onOpenPasswordModal,
  onStart2FAEnrollment,
  onConfirm2FAEnrollment,
  onDisable2FA,
}) => {
  const is2FA = Boolean(twoFactor?.enabled);
  const [requestedAction, setRequestedAction] = useState<boolean | null>(null);
  const [currentPassword, setCurrentPassword] = useState('');
  const [enrollmentCode, setEnrollmentCode] = useState('');
  const [enrollmentPending, setEnrollmentPending] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const confirm2FAChange = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (requestedAction === null || !currentPassword.trim() || isSubmitting) return;
    setIsSubmitting(true);
    try {
      const succeeded = requestedAction
        ? await onStart2FAEnrollment(currentPassword)
        : await onDisable2FA(currentPassword);
      if (succeeded) {
        setCurrentPassword('');
        if (requestedAction) {
          setEnrollmentPending(true);
        } else {
          setRequestedAction(null);
        }
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const confirmEnrollment = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!/^\d{6}$/.test(enrollmentCode) || isSubmitting) return;
    setIsSubmitting(true);
    try {
      if (await onConfirm2FAEnrollment(enrollmentCode)) {
        setRequestedAction(null);
        setEnrollmentPending(false);
        setEnrollmentCode('');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const cancel2FAChange = () => {
    setRequestedAction(null);
    setCurrentPassword('');
    setEnrollmentCode('');
    setEnrollmentPending(false);
  };

  return (
    <div className="space-y-6">
      <AdminProfileMasterPasswordCard onOpenPasswordModal={onOpenPasswordModal} />

      {/* 2. Two-Factor Authentication (2FA) */}
      <div className="rounded-3xl border border-slate-200/90 bg-white p-6 md:p-8 shadow-xs hover:border-blue-200 transition-all duration-200">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-start gap-3">
            <div className="p-2.5 rounded-2xl bg-indigo-50 text-indigo-600 border border-indigo-200/80">
              <Smartphone className="w-5 h-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-base font-bold font-display text-slate-900">
                  Two-Factor Authentication (2FA)
                </h3>
                <span
                  className={`text-[10px] font-mono px-2 py-0.5 rounded-full font-bold ${is2FA
                    ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                    : 'bg-rose-50 text-rose-700 border border-rose-200'
                    }`}
                >
                  {is2FA ? 'ENFORCED â€¢ ACTIVE' : 'DISABLED'}
                </span>
              </div>
              <p className="text-xs text-slate-500 mt-1 max-w-lg">
                Require a one-time email code during sign-in. Confirm security changes with your current password.
              </p>
            </div>
          </div>

          <button
            type="button"
            disabled={requestedAction !== null}
            onClick={() => {
              setRequestedAction(!is2FA);
              setCurrentPassword('');
            }}
            className={`px-4 py-2 rounded-xl text-xs font-semibold transition-colors cursor-pointer shrink-0 ${is2FA
              ? 'border border-rose-200 text-rose-600 hover:bg-rose-50'
              : 'bg-emerald-600 hover:bg-emerald-700 text-white'
              } disabled:cursor-not-allowed disabled:opacity-50`}
          >
            {is2FA ? 'Disable 2FA' : 'Enable 2FA Protection'}
          </button>
        </div>
        {requestedAction !== null && !enrollmentPending && (
          <form onSubmit={confirm2FAChange} className="mt-6 max-w-md space-y-3 border-t border-slate-100 pt-5">
            <label htmlFor="two-factor-current-password" className="block text-xs font-semibold text-slate-700">
              Confirm your current password to {requestedAction ? 'enable' : 'disable'} 2FA
            </label>
            <input
              id="two-factor-current-password"
              type="password"
              autoComplete="current-password"
              required
              value={currentPassword}
              onChange={(event) => setCurrentPassword(event.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
            />
            <div className="flex gap-2">
              <button
                type="submit"
                disabled={!currentPassword.trim() || isSubmitting}
                className="rounded-xl bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {isSubmitting ? 'Verifyingâ€¦' : 'Confirm change'}
              </button>
              <button
                type="button"
                disabled={isSubmitting}
                onClick={cancel2FAChange}
                className="rounded-xl border border-slate-300 px-4 py-2 text-xs font-semibold text-slate-700 disabled:opacity-50"
              >
                Cancel
              </button>
            </div>
          </form>
        )}
        {requestedAction === true && enrollmentPending && (
          <form onSubmit={confirmEnrollment} className="mt-6 max-w-md space-y-3 border-t border-slate-100 pt-5">
            <label htmlFor="two-factor-enrollment-code" className="block text-xs font-semibold text-slate-700">
              Enter the six-digit code sent to your account email
            </label>
            <input
              id="two-factor-enrollment-code"
              type="text"
              inputMode="numeric"
              autoComplete="one-time-code"
              pattern="[0-9]{6}"
              maxLength={6}
              required
              value={enrollmentCode}
              onChange={(event) => setEnrollmentCode(event.target.value.replace(/\D/g, '').slice(0, 6))}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm tracking-[0.3em] text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600"
            />
            <div className="flex gap-2">
              <button
                type="submit"
                disabled={!/^\d{6}$/.test(enrollmentCode) || isSubmitting}
                className="rounded-xl bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {isSubmitting ? 'Verifyingâ€¦' : 'Verify and enable'}
              </button>
              <button
                type="button"
                disabled={isSubmitting}
                onClick={cancel2FAChange}
                className="rounded-xl border border-slate-300 px-4 py-2 text-xs font-semibold text-slate-700 disabled:opacity-50"
              >
                Cancel
              </button>
            </div>
          </form>
        )}
      </div>

      <AuthenticatorManagementPanel />

      {/* 3. Super Admin RBAC Privileges */}
      <div className="rounded-3xl border border-slate-200/90 bg-white p-6 md:p-8 shadow-xs hover:border-blue-200 transition-all duration-200">
        <div className="flex items-center gap-3 mb-4">
          <div className="p-2.5 rounded-2xl bg-amber-50 text-amber-600 border border-amber-200/80">
            <ShieldCheck className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-bold font-display text-slate-900">
              Root Cluster Authority & RBAC Scope
            </h3>
            <p className="text-xs text-slate-500">
              Authoritative security clearance level assigned to this system admin account.
            </p>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          <div className="p-3.5 bg-slate-50 rounded-2xl border border-slate-200/60">
            <div className="text-[10px] font-mono uppercase text-slate-400 font-bold">Clearance Level</div>
            <div className="text-sm font-bold text-slate-900 mt-0.5">Tier-0 Root (SUPER_ADMIN)</div>
          </div>
          <div className="p-3.5 bg-slate-50 rounded-2xl border border-slate-200/60">
            <div className="text-[10px] font-mono uppercase text-slate-400 font-bold">Audit Policy</div>
            <div className="text-sm font-bold text-slate-900 mt-0.5">Immutable SHA-256 Trail</div>
          </div>
          <div className="p-3.5 bg-slate-50 rounded-2xl border border-slate-200/60">
            <div className="text-[10px] font-mono uppercase text-slate-400 font-bold">Access Scope</div>
            <div className="text-sm font-bold text-slate-900 mt-0.5">All Tenants & Clusters</div>
          </div>
        </div>
      </div>
    </div>
  );
};


