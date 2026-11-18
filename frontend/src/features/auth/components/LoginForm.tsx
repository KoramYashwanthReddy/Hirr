import React, { FormEvent } from 'react';
import { Eye, EyeOff, ArrowRight, Loader2, AlertCircle } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';

interface LoginFormProps {
  email: string;
  setEmail: (val: string) => void;
  password: string;
  setPassword: (val: string) => void;
  rememberMe: boolean;
  setRememberMe: (val: boolean) => void;
  showPassword: boolean;
  setShowPassword: (val: boolean) => void;
  isLoading: boolean;
  errorMessage: string | null;
  onSubmit: (e: FormEvent) => void;
}

export const LoginForm: React.FC<LoginFormProps> = ({
  email,
  setEmail,
  password,
  setPassword,
  rememberMe,
  setRememberMe,
  showPassword,
  setShowPassword,
  isLoading,
  errorMessage,
  onSubmit,
}) => {
  return (
    <form onSubmit={onSubmit} className={authStyles.form} noValidate>
      {/* Error alert banner */}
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

      {/* Email input */}
      <div className={authStyles.fieldGroup}>
        <label htmlFor="login-email-input" className={authStyles.label}>
          Work email address
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="login-email-input"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="name@company.com"
            required
            autoComplete="username email"
            spellCheck="false"
            disabled={isLoading}
            className={authStyles.input}
          />
        </div>
      </div>

      {/* Password input */}
      <div className={authStyles.fieldGroup}>
        <label htmlFor="login-pass-input" className={authStyles.label}>
          Password
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="login-pass-input"
            type={showPassword ? 'text' : 'password'}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            placeholder="Enter password"
            required
            autoComplete="current-password"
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
      </div>

      {/* Utility row: Remember me & Forgot Password */}
      <div className={authStyles.utilityRow}>
        <label className={authStyles.checkboxLabel} htmlFor="remember-me-checkbox">
          <input
            id="remember-me-checkbox"
            type="checkbox"
            checked={rememberMe}
            onChange={(e) => setRememberMe(e.target.checked)}
            className={authStyles.checkbox}
            disabled={isLoading}
          />
          <span>Remember me</span>
        </label>
        <a href="/auth/forgot-password/" className={authStyles.forgotLink}>
          Forgot password?
        </a>
      </div>

      {/* Submit button */}
      <button
        type="submit"
        disabled={isLoading}
        id="btn-submit-login"
        className={authStyles.submitButton}
      >
        {isLoading ? (
          <>
            <Loader2 className="w-4 h-4 animate-spin" />
            <span>Signing in...</span>
          </>
        ) : (
          <>
            <span>Continue to Workspace</span>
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

      <div className="text-center pt-3 border-t border-slate-100 text-xs text-slate-500">
        Don&apos;t have an account?{' '}
        <a
          href="/auth/register/"
          className="text-blue-600 hover:text-blue-700 font-semibold hover:underline"
        >
          Create an account
        </a>
      </div>
    </form>
  );
};
