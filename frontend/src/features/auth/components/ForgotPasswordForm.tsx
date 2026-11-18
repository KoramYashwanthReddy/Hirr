import React, { FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { Mail, ArrowRight, ArrowLeft, Loader2, AlertCircle } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';

interface ForgotPasswordFormProps {
  email: string;
  setEmail: (val: string) => void;
  isLoading: boolean;
  errorMessage: string | null;
  onSubmit: (e: FormEvent) => void;
}

export const ForgotPasswordForm: React.FC<ForgotPasswordFormProps> = ({
  email,
  setEmail,
  isLoading,
  errorMessage,
  onSubmit,
}) => {
  return (
    <div className="space-y-6">
      <div className="text-center">
        <div className="w-12 h-12 rounded-full bg-slate-100 text-slate-700 flex items-center justify-center mx-auto mb-3">
          <Mail className="w-6 h-6" aria-hidden="true" />
        </div>
        <h1 className={authStyles.title}>Forgot your password?</h1>
        <p className={authStyles.subtitle}>
          Enter the email address linked to your Hyrr account and we&apos;ll send you a secure reset link.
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
        <div className={authStyles.fieldGroup}>
          <label htmlFor="forgot-email" className={authStyles.label}>
            Work email
          </label>
          <div className={authStyles.inputWrapper}>
            <input
              id="forgot-email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="name@company.com"
              required
              autoComplete="email"
              spellCheck={false}
              disabled={isLoading}
              className={authStyles.input}
            />
          </div>
        </div>

        <button
          type="submit"
          disabled={isLoading || !email.trim()}
          className={authStyles.submitButton}
        >
          {isLoading ? (
            <>
              <Loader2 className="w-4 h-4 animate-spin" />
              <span>Sending reset link...</span>
            </>
          ) : (
            <>
              <span>Send Reset Link</span>
              <ArrowRight className="w-4 h-4 transition-transform group-hover:translate-x-0.5" />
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
