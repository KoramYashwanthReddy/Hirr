import React, { FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { KeyRound, Eye, EyeOff, ArrowRight, ArrowLeft, Loader2, AlertCircle, Check } from 'lucide-react';
import { PasswordStrengthMeter } from './PasswordStrengthMeter';
import { PasswordStrengthResult } from '../types/auth.types';
import { authStyles } from '../styles/auth.styles';

interface ResetPasswordFormProps {
  newPassword: string;
  setNewPassword: (val: string) => void;
  confirmPassword: string;
  setConfirmPassword: (val: string) => void;
  showPassword: boolean;
  setShowPassword: (val: boolean) => void;
  showConfirmPassword: boolean;
  setShowConfirmPassword: (val: boolean) => void;
  strength: PasswordStrengthResult;
  isLoading: boolean;
  errorMessage: string | null;
  onSubmit: (e: FormEvent) => void;
}

export const ResetPasswordForm: React.FC<ResetPasswordFormProps> = ({
  newPassword,
  setNewPassword,
  confirmPassword,
  setConfirmPassword,
  showPassword,
  setShowPassword,
  showConfirmPassword,
  setShowConfirmPassword,
  strength,
  isLoading,
  errorMessage,
  onSubmit,
}) => {
  const passwordLength = Array.from(newPassword).length;
  const isMatch = Boolean(confirmPassword && newPassword === confirmPassword);
  const isMismatch = Boolean(confirmPassword && newPassword !== confirmPassword);

  return (
    <div className="space-y-6">
      <div className="text-center">
        <div className="w-12 h-12 rounded-full bg-slate-100 text-slate-700 flex items-center justify-center mx-auto mb-3">
          <KeyRound className="w-6 h-6" aria-hidden="true" />
        </div>
        <h1 className={authStyles.title}>Set new password</h1>
        <p className={authStyles.subtitle}>
          Create a strong password for your account. You&apos;ll use it to sign in next time.
        </p>
      </div>

      {errorMessage && (
        <div
          role="alert"
          aria-live="assertive"
          className={`${authStyles.alertBanner} ${authStyles.alertBannerError} flex items-start gap-2.5`}
        >
          <AlertCircle className="w-4 h-4 text-red-600 shrink-0 mt-0.5" />
          <span className="flex-1">{errorMessage}</span>
        </div>
      )}

      <form onSubmit={onSubmit} className={authStyles.form} noValidate>
        {/* New Password */}
        <div className={authStyles.fieldGroup}>
          <label htmlFor="new-password" className={authStyles.label}>
            New password
          </label>
          <div className={authStyles.inputWrapper}>
            <input
              id="new-password"
              type={showPassword ? 'text' : 'password'}
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              placeholder="15 to 128 characters"
              required
              minLength={15}
              maxLength={128}
              autoComplete="new-password"
              disabled={isLoading}
              className={authStyles.inputWithIcon}
            />
            <button
              type="button"
              onClick={() => setShowPassword(!showPassword)}
              className={authStyles.togglePassBtn}
              aria-label={showPassword ? 'Hide password' : 'Show password'}
            >
              {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
            </button>
          </div>
          <PasswordStrengthMeter strength={strength} visible={Boolean(newPassword)} />
        </div>

        {/* Confirm Password */}
        <div className={authStyles.fieldGroup}>
          <label htmlFor="confirm-new-password" className={authStyles.label}>
            Confirm password
          </label>
          <div className={authStyles.inputWrapper}>
            <input
              id="confirm-new-password"
              type={showConfirmPassword ? 'text' : 'password'}
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              placeholder="Re-enter your password"
              required
              minLength={15}
              maxLength={128}
              autoComplete="new-password"
              disabled={isLoading}
              className={authStyles.inputWithIcon}
            />
            <button
              type="button"
              onClick={() => setShowConfirmPassword(!showConfirmPassword)}
              className={authStyles.togglePassBtn}
              aria-label={showConfirmPassword ? 'Hide password' : 'Show password'}
            >
              {showConfirmPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
            </button>
          </div>

          {isMatch && (
            <div className="flex items-center gap-1.5 text-xs text-emerald-600 pt-1 font-medium">
              <Check className="w-3.5 h-3.5" />
              <span>Passwords match</span>
            </div>
          )}
          {isMismatch && (
            <p className="text-xs text-red-500 pt-1 font-medium">Passwords do not match.</p>
          )}
        </div>

        <button
          type="submit"
          disabled={isLoading || passwordLength < 15 || passwordLength > 128 || isMismatch || !confirmPassword}
          className={authStyles.submitButton}
        >
          {isLoading ? (
            <>
              <Loader2 className="w-4 h-4 animate-spin" />
              <span>Updating password...</span>
            </>
          ) : (
            <>
              <span>Reset Password</span>
              <ArrowRight className="w-4 h-4" />
            </>
          )}
        </button>
      </form>

      <div className="text-center pt-2">
        <Link
          to="/login"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-slate-800 transition-colors"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          <span>Back to Sign In</span>
        </Link>
      </div>
    </div>
  );
};
