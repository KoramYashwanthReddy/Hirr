import React from 'react';
import { Link } from 'react-router-dom';
import { AlertCircle, ArrowRight, CheckCircle2, Eye, EyeOff, Loader2, RefreshCw } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';
import { useInvitationAcceptance } from '../hooks/useInvitationAcceptance';
import { InvitationSummaryCard } from '../components/InvitationSummaryCard';

export const InvitationAcceptanceSection: React.FC = () => {
  const s = useInvitationAcceptance();

  if (s.isLoading) {
    return (
      <section aria-labelledby="invitation-loading-title" aria-busy="true" className={authStyles.card}>
        <div className="py-10 flex flex-col items-center justify-center gap-3 text-center">
          <Loader2 className="w-7 h-7 animate-spin text-[#2563EB]" />
          <h1 id="invitation-loading-title" className={authStyles.title}>
            Verifying your invitation
          </h1>
          <p className={authStyles.subtitle}>Please wait while we validate your workspace invitation.</p>
        </div>
      </section>
    );
  }

  if (s.loadError) {
    return (
      <section aria-labelledby="invitation-error-title" className={authStyles.card}>
        <div className="space-y-4 text-center">
          <div className="mx-auto w-11 h-11 rounded-full bg-red-50 text-red-600 flex items-center justify-center border border-red-200">
            <AlertCircle className="w-5 h-5" />
          </div>
          <h1 id="invitation-error-title" className={authStyles.title}>Unable to verify invitation</h1>
          <p className={authStyles.subtitle}>{s.loadError}</p>
          <div className="flex items-center justify-center gap-3 pt-2">
            {s.token && (
              <button
                type="button"
                onClick={s.retryValidation}
                className="inline-flex items-center gap-2 px-4 py-2 rounded-lg text-xs font-semibold bg-[#2563EB] text-white hover:bg-[#1D4ED8] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 focus-visible:ring-offset-2 cursor-pointer"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                Retry Verification
              </button>
            )}
            <Link to="/login" className="px-4 py-2 rounded-lg text-xs font-semibold border border-[#E4E4E7] text-[#09090B] hover:bg-slate-50">
              Go to Sign In
            </Link>
          </div>
        </div>
      </section>
    );
  }

  const v = s.validation;
  if (!v || !v.valid) {
    return (
      <section aria-labelledby="invitation-invalid-title" className={authStyles.card}>
        <div className="space-y-4">
          <div className="flex items-start gap-3 p-3.5 rounded-xl bg-amber-50 border border-amber-200 text-amber-900">
            <AlertCircle className="w-5 h-5 text-amber-600 shrink-0 mt-0.5" />
            <div className="space-y-1">
              <h1 id="invitation-invalid-title" className="font-display font-semibold text-base">
                Invitation Unavailable
              </h1>
              <p className="text-xs leading-relaxed">
                {v?.statusMessage || 'This invitation link is invalid, expired, or no longer active.'}
              </p>
            </div>
          </div>
          {v?.invitedEmail && <InvitationSummaryCard invitation={v} />}
          <div className="flex flex-col sm:flex-row gap-2.5 pt-1">
            <Link to="/login" className={authStyles.submitButton}>
              Sign In to HirrApp
              <ArrowRight className="w-4 h-4" />
            </Link>
            <Link
              to="/landing/contact"
              className="inline-flex items-center justify-center px-4 py-2.5 rounded-xl text-xs font-semibold border border-[#E4E4E7] text-[#52525B] hover:text-[#09090B] hover:bg-slate-50"
            >
              Contact Support
            </Link>
          </div>
        </div>
      </section>
    );
  }

  return (
    <section aria-labelledby="invitation-accept-title" className={authStyles.card}>
      <div className="space-y-5">
        <div>
          <h1 id="invitation-accept-title" className={authStyles.title}>
            Join {v.companyName || 'Workspace'}
          </h1>
          <p className={authStyles.subtitle}>
            Review your workspace invitation details and complete setup to activate your role.
          </p>
        </div>

        <InvitationSummaryCard invitation={v} />

        {s.submitError && (
          <div role="alert" className={`${authStyles.alertBanner} ${authStyles.alertBannerError} flex items-start gap-2`}>
            <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
            <span>{s.submitError}</span>
          </div>
        )}

        {v.isAlreadyMember ? (
          <div className="space-y-3">
            <div className="flex items-center gap-2.5 p-3 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs">
              <CheckCircle2 className="w-4 h-4 shrink-0" />
              <span>You are already a member of {v.companyName}.</span>
            </div>
            <button type="button" onClick={() => s.handleAccept()} disabled={s.isSubmitting} className={authStyles.submitButton}>
              {s.isSubmitting ? <Loader2 className="w-4 h-4 animate-spin" /> : <ArrowRight className="w-4 h-4" />}
              Continue to Role Activation
            </button>
          </div>
        ) : v.requiresAccountCreation ? (
          <form onSubmit={s.handleAccept} className="space-y-4" noValidate>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label htmlFor="inv-first-name" className={authStyles.label}>First Name</label>
                <input
                  id="inv-first-name"
                  type="text"
                  required
                  value={s.firstName}
                  onChange={(e) => s.setFirstName(e.target.value)}
                  className={authStyles.input}
                  placeholder="First name"
                />
              </div>
              <div>
                <label htmlFor="inv-last-name" className={authStyles.label}>Last Name</label>
                <input
                  id="inv-last-name"
                  type="text"
                  required
                  value={s.lastName}
                  onChange={(e) => s.setLastName(e.target.value)}
                  className={authStyles.input}
                  placeholder="Last name"
                />
              </div>
            </div>
            <div>
              <label htmlFor="inv-password" className={authStyles.label}>Create Password</label>
              <div className="relative">
                <input
                  id="inv-password"
                  type={s.showPassword ? 'text' : 'password'}
                  required
                  minLength={15}
                  maxLength={512}
                  value={s.password}
                  onChange={(e) => s.setPassword(e.target.value)}
                  className={`${authStyles.input} pr-10`}
                  placeholder="15 to 256 characters"
                />
                <button
                  type="button"
                  onClick={() => s.setShowPassword(!s.showPassword)}
                  aria-label={s.showPassword ? 'Hide password' : 'Show password'}
                  className="absolute right-3 top-1/2 -translate-y-1/2 text-[#71717A] hover:text-[#09090B] cursor-pointer"
                >
                  {s.showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                </button>
              </div>
            </div>
            <div>
              <label htmlFor="inv-confirm-password" className={authStyles.label}>Confirm Password</label>
              <input
                id="inv-confirm-password"
                type={s.showPassword ? 'text' : 'password'}
                required
                value={s.confirmPassword}
                onChange={(e) => s.setConfirmPassword(e.target.value)}
                className={authStyles.input}
                placeholder="Re-enter password"
              />
            </div>
            <button type="submit" disabled={s.isSubmitting} className={authStyles.submitButton}>
              {s.isSubmitting ? <Loader2 className="w-4 h-4 animate-spin" /> : null}
              {s.isSubmitting ? 'Creating account & joining...' : 'Create Account & Accept Invitation'}
            </button>
          </form>
        ) : s.isAuthenticated ? (
          <button type="button" onClick={() => s.handleAccept()} disabled={s.isSubmitting} className={authStyles.submitButton}>
            {s.isSubmitting ? <Loader2 className="w-4 h-4 animate-spin" /> : <CheckCircle2 className="w-4 h-4" />}
            {s.isSubmitting ? 'Activating membership...' : 'Accept Invitation & Join Workspace'}
          </button>
        ) : (
          <div className="space-y-3">
            <p className="text-xs text-[#52525B]">
              An account already exists for <strong>{v.invitedEmail}</strong>. Sign in to accept this invitation.
            </p>
            <Link
              to={`/login?inviteToken=${encodeURIComponent(s.token)}&email=${encodeURIComponent(v.invitedEmail)}`}
              className={authStyles.submitButton}
            >
              Sign In to Accept Invitation
              <ArrowRight className="w-4 h-4" />
            </Link>
          </div>
        )}
      </div>
    </section>
  );
};
