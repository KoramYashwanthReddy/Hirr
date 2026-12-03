import React, { useState } from 'react';
import { Lock, Eye, EyeOff, AlertCircle, CheckCheck, CheckCircle2, ArrowLeft, ArrowRight, Loader2 } from 'lucide-react';

interface PasswordValidation {
  hasMinLength: boolean;
  hasUpper: boolean;
  hasLower: boolean;
  hasDigit: boolean;
  hasSpecial: boolean;
  matchesConfirm: boolean;
  isNotCommon: boolean;
  score: number;
  isValid: boolean;
}

interface ActivationSecurityStepProps {
  currentPassword: string;
  onCurrentPasswordChange: (v: string) => void;
  newPassword: string;
  onNewPasswordChange: (v: string) => void;
  confirmPassword: string;
  onConfirmPasswordChange: (v: string) => void;
  passwordValidation: PasswordValidation;
  passwordError: string | null;
  passwordSuccess: string | null;
  isChangingPassword: boolean;
  onSubmit: (e: React.FormEvent) => void;
  onBack: () => void;
}

export const ActivationSecurityStep: React.FC<ActivationSecurityStepProps> = ({
  currentPassword,
  onCurrentPasswordChange,
  newPassword,
  onNewPasswordChange,
  confirmPassword,
  onConfirmPasswordChange,
  passwordValidation,
  passwordError,
  passwordSuccess,
  isChangingPassword,
  onSubmit,
  onBack,
}) => {
  const [showCurrentPassword, setShowCurrentPassword] = useState(false);
  const [showNewPassword, setShowNewPassword] = useState(false);

  return (
    <div className="space-y-6 animate-in fade-in slide-in-from-bottom-2 duration-200">
      <div className="bg-gradient-to-r from-blue-900 via-indigo-900 to-slate-900 text-white p-5 rounded-2xl shadow-sm space-y-2">
        <div className="flex items-center gap-2">
          <Lock size={16} className="text-blue-300" />
          <span className="text-[10px] font-mono font-bold tracking-widest text-blue-200 uppercase">
            Zero-Trust Security Baseline
          </span>
          <span className="px-2 py-0.5 rounded-full text-[9px] font-extrabold bg-blue-500/30 text-blue-200 border border-blue-400/30">
            Argon2id Enforced
          </span>
        </div>
        <h3 className="text-sm sm:text-base font-bold font-display text-white">
          Mandatory Enterprise Credential Hardening
        </h3>
        <p className="text-xs text-blue-100/90 leading-relaxed max-w-2xl">
          To comply with HirrApp enterprise security governance, all workspace administrators and verified recruiters must update and set their high-entropy master password before accessing production candidate telemetry.
        </p>
      </div>

      {passwordError && (
        <div className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs flex items-start gap-2.5">
          <AlertCircle size={15} className="text-rose-600 shrink-0 mt-0.5" />
          <span>{passwordError}</span>
        </div>
      )}

      {passwordSuccess && (
        <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center gap-2.5">
          <CheckCheck size={16} className="text-emerald-600 shrink-0" />
          <span>{passwordSuccess}</span>
        </div>
      )}

      <form onSubmit={onSubmit} className="bg-white p-5 sm:p-6 rounded-2xl border border-zinc-200 shadow-2xs space-y-5">
        <div className="space-y-4">
          <div>
            <label className="block text-xs font-semibold text-zinc-700 mb-1">
              Current Password *
            </label>
            <div className="relative">
              <input
                type={showCurrentPassword ? 'text' : 'password'}
                required
                value={currentPassword}
                onChange={(e) => onCurrentPasswordChange(e.target.value)}
                placeholder="Enter your current password"
                className="w-full px-3.5 py-2.5 pr-10 text-xs rounded-xl border border-zinc-300 focus:outline-none focus:ring-2 focus:ring-blue-600"
              />
              <button
                type="button"
                onClick={() => setShowCurrentPassword(!showCurrentPassword)}
                className="absolute right-3 top-2.5 text-zinc-400 hover:text-zinc-600 p-1 cursor-pointer"
              >
                {showCurrentPassword ? <EyeOff size={14} /> : <Eye size={14} />}
              </button>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-zinc-700 mb-1">
              New Enterprise Password * <span className="text-zinc-400 font-normal">(15 - 128 characters)</span>
            </label>
            <div className="relative">
              <input
                type={showNewPassword ? 'text' : 'password'}
                required
                value={newPassword}
                onChange={(e) => onNewPasswordChange(e.target.value)}
                placeholder="Create strong new password (minimum 15 characters)"
                className="w-full px-3.5 py-2.5 pr-10 text-xs rounded-xl border border-zinc-300 focus:outline-none focus:ring-2 focus:ring-blue-600"
              />
              <button
                type="button"
                onClick={() => setShowNewPassword(!showNewPassword)}
                className="absolute right-3 top-2.5 text-zinc-400 hover:text-zinc-600 p-1 cursor-pointer"
              >
                {showNewPassword ? <EyeOff size={14} /> : <Eye size={14} />}
              </button>
            </div>

            <div className="mt-2 space-y-1">
              <div className="h-1.5 w-full bg-zinc-100 rounded-full overflow-hidden">
                <div
                  className={`h-full transition-all duration-300 ${
                    passwordValidation.score >= 85
                      ? 'bg-emerald-500'
                      : passwordValidation.score >= 60
                      ? 'bg-blue-500'
                      : passwordValidation.score >= 35
                      ? 'bg-amber-500'
                      : 'bg-rose-500'
                  }`}
                  style={{ width: `${passwordValidation.score}%` }}
                />
              </div>
              <div className="flex justify-between text-[10px] text-zinc-500">
                <span>Entropy Score: {passwordValidation.score}%</span>
                <span className="font-semibold text-zinc-700">
                  {passwordValidation.score >= 85 ? 'Strong Password' : passwordValidation.score >= 60 ? 'Good' : 'Needs More Length / Complexity'}
                </span>
              </div>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-zinc-700 mb-1">
              Confirm New Password *
            </label>
            <input
              type="password"
              required
              value={confirmPassword}
              onChange={(e) => onConfirmPasswordChange(e.target.value)}
              placeholder="Re-enter your new password"
              className={`w-full px-3.5 py-2.5 text-xs rounded-xl border focus:outline-none focus:ring-2 ${
                confirmPassword && !passwordValidation.matchesConfirm
                  ? 'border-rose-300 focus:ring-rose-500 bg-rose-50/20'
                  : 'border-zinc-300 focus:ring-blue-600'
              }`}
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 pt-2 text-[11px] text-zinc-600 bg-zinc-50 p-3 rounded-xl border border-zinc-200/80">
            <div className="flex items-center gap-1.5">
              <CheckCircle2 size={13} className={passwordValidation.hasMinLength ? 'text-emerald-600' : 'text-zinc-300'} />
              <span>15 to 128 characters long</span>
            </div>
            <div className="flex items-center gap-1.5">
              <CheckCircle2 size={13} className={passwordValidation.hasUpper && passwordValidation.hasLower ? 'text-emerald-600' : 'text-zinc-300'} />
              <span>Upper &amp; lowercase characters</span>
            </div>
            <div className="flex items-center gap-1.5">
              <CheckCircle2 size={13} className={passwordValidation.hasDigit && passwordValidation.hasSpecial ? 'text-emerald-600' : 'text-zinc-300'} />
              <span>Numbers &amp; special symbols</span>
            </div>
            <div className="flex items-center gap-1.5">
              <CheckCircle2 size={13} className={passwordValidation.matchesConfirm ? 'text-emerald-600' : 'text-zinc-300'} />
              <span>Password confirmation match</span>
            </div>
          </div>
        </div>

        <div className="flex items-center justify-between pt-4 border-t border-zinc-100">
          <button
            type="button"
            onClick={onBack}
            className="inline-flex items-center gap-1 px-4 py-2 text-xs font-semibold text-zinc-600 hover:text-zinc-900 cursor-pointer"
          >
            <ArrowLeft size={13} />
            <span>Back to Role</span>
          </button>

          <button
            type="submit"
            disabled={isChangingPassword || !passwordValidation.isValid || !currentPassword}
            className="inline-flex items-center gap-2 px-6 py-2.5 rounded-xl text-xs font-bold bg-blue-600 hover:bg-blue-700 text-white shadow-md disabled:opacity-50 transition-all cursor-pointer"
          >
            {isChangingPassword ? (
              <>
                <Loader2 size={14} className="animate-spin" />
                <span>Securing Credentials...</span>
              </>
            ) : (
              <>
                <span>Change Password &amp; Launch</span>
                <ArrowRight size={14} />
              </>
            )}
          </button>
        </div>
      </form>
    </div>
  );
};
