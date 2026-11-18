import React, { FormEvent } from 'react';
import { Eye, EyeOff, ArrowRight, Loader2, AlertCircle } from 'lucide-react';
import { PasswordStrengthMeter } from './PasswordStrengthMeter';
import { PasswordStrengthResult } from '../types/auth.types';
import { authStyles } from '../styles/auth.styles';

interface RegisterFormProps {
  email: string;
  setEmail: (val: string) => void;
  password: string;
  setPassword: (val: string) => void;
  confirmPassword: string;
  setConfirmPassword: (val: string) => void;
  termsAccepted: boolean;
  setTermsAccepted: (val: boolean) => void;
  showPassword: boolean;
  setShowPassword: (val: boolean) => void;
  strength: PasswordStrengthResult;
  isLoading: boolean;
  errorMessage: string | null;
  onSubmit: (e: FormEvent) => void;
}

export const RegisterForm: React.FC<RegisterFormProps> = ({
  email,
  setEmail,
  password,
  setPassword,
  confirmPassword,
  setConfirmPassword,
  termsAccepted,
  setTermsAccepted,
  showPassword,
  setShowPassword,
  strength,
  isLoading,
  errorMessage,
  onSubmit,
}) => {
  const [showStrength, setShowStrength] = React.useState(false);

  const isAllMatched =
    strength.checks.length &&
    strength.checks.upper &&
    strength.checks.lower &&
    strength.checks.number &&
    strength.checks.special;

  const isMeterVisible = (showStrength || password.length > 0) && !isAllMatched;

  return (
    <form onSubmit={onSubmit} className={authStyles.form} noValidate>
      {errorMessage && (
        <div
          role="alert"
          aria-live="assertive"
          className={`${authStyles.alertBanner} ${authStyles.alertBannerError} flex items-start gap-2.5 animate-in fade-in duration-200`}
        >
          <AlertCircle className="w-4 h-4 text-red-600 shrink-0 mt-0.5" />
          <span className="flex-1">{errorMessage}</span>
        </div>
      )}

      {/* Work Email */}
      <div className={authStyles.fieldGroup}>
        <label htmlFor="reg-email-input" className={authStyles.label}>
          Work email address
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="reg-email-input"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="name@company.com"
            required
            autoComplete="email"
            spellCheck="false"
            disabled={isLoading}
            className={authStyles.input}
          />
        </div>
      </div>

      {/* Password */}
      <div className={authStyles.fieldGroup}>
        <label htmlFor="reg-pass-input" className={authStyles.label}>
          Password
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="reg-pass-input"
            type={showPassword ? 'text' : 'password'}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            onFocus={() => setShowStrength(true)}
            placeholder="Create a strong password (min 12 chars)"
            required
            autoComplete="new-password"
            disabled={isLoading}
            className={authStyles.inputWithIcon}
          />
          <button
            type="button"
            onClick={() => setShowPassword(!showPassword)}
            aria-label={showPassword ? 'Hide password' : 'Show password'}
            className={authStyles.togglePassBtn}
            tabIndex={-1}
          >
            {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
          </button>
        </div>
        <PasswordStrengthMeter strength={strength} visible={isMeterVisible} />
      </div>

      {/* Confirm Password */}
      <div className={authStyles.fieldGroup}>
        <label htmlFor="reg-confirm-input" className={authStyles.label}>
          Confirm password
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="reg-confirm-input"
            type={showPassword ? 'text' : 'password'}
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            placeholder="Re-enter your password"
            required
            autoComplete="new-password"
            disabled={isLoading}
            className={authStyles.input}
          />
        </div>
        {confirmPassword && password !== confirmPassword && (
          <p className="text-[11px] text-red-500 font-medium">Passwords do not match.</p>
        )}
      </div>

      {/* Terms & Conditions Agreement */}
      <div className="pt-1">
        <label className="flex items-start gap-2.5 text-xs text-slate-600 cursor-pointer select-none" htmlFor="reg-terms-checkbox">
          <input
            id="reg-terms-checkbox"
            type="checkbox"
            checked={termsAccepted}
            onChange={(e) => setTermsAccepted(e.target.checked)}
            className="mt-0.5 h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500/20 cursor-pointer"
            disabled={isLoading}
          />
          <span className="leading-relaxed">
            I agree to the{' '}
            <a href="/landing/terms" target="_blank" rel="noreferrer" className="font-semibold text-blue-600 hover:underline">
              Terms of Service
            </a>{' '}
            and{' '}
            <a href="/landing/privacy" target="_blank" rel="noreferrer" className="font-semibold text-blue-600 hover:underline">
              Privacy Policy
            </a>
            .
          </span>
        </label>
      </div>

      {/* Submit Button */}
      <button
        type="submit"
        disabled={isLoading || !termsAccepted}
        id="btn-submit-register"
        className={authStyles.submitButton}
      >
        {isLoading ? (
          <>
            <Loader2 className="w-4 h-4 animate-spin" />
            <span>Sending verification code...</span>
          </>
        ) : (
          <>
            <span>Create Account</span>
            <ArrowRight className="w-4 h-4 transition-transform group-hover:translate-x-0.5" />
          </>
        )}
      </button>

      {/* Keyboard Hint */}
      <div className={authStyles.keyHint}>
        <span>Press</span>
        <kbd className={authStyles.kbdPill}>↵ Enter</kbd>
        <span>to submit</span>
      </div>

      {/* Switch to Login */}
      <div className="text-center pt-3 border-t border-slate-100 text-xs text-slate-500">
        Already have an account?{' '}
        <a
          href="/auth/login/"
          className="text-blue-600 hover:text-blue-700 font-semibold hover:underline"
        >
          Sign in
        </a>
      </div>
    </form>
  );
};
