import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Clock, Mail } from 'lucide-react';
import { authStyles } from '../styles/auth.styles';

export const InvitationExpiredSection: React.FC = () => {
  const params = new URLSearchParams(window.location.search);
  const email = params.get('email')?.trim() || '';

  return (
    <section aria-labelledby="invitation-expired-title" className={authStyles.card}>
      <div className="space-y-5">
        <div className="flex items-start gap-3">
          <div className="w-11 h-11 rounded-xl bg-amber-50 border border-amber-200 text-amber-600 flex items-center justify-center shrink-0">
            <Clock className="w-5 h-5" />
          </div>
          <div>
            <h1 id="invitation-expired-title" className={authStyles.title}>
              Invitation Link Expired
            </h1>
            <p className={authStyles.subtitle}>
              For workspace security, team invitation links expire after their validity window.
            </p>
          </div>
        </div>

        {email && (
          <div className="flex items-center gap-2.5 p-3 rounded-lg bg-[#FAFAFA] border border-[#E4E4E7] text-xs text-[#52525B]">
            <Mail className="w-4 h-4 text-[#71717A] shrink-0" />
            <span>
              Invited account: <strong className="text-[#09090B]">{email}</strong>
            </span>
          </div>
        )}

        <div className="rounded-lg bg-slate-50 border border-slate-200/80 p-3.5 text-xs text-[#52525B] space-y-1.5">
          <p className="font-semibold text-[#09090B]">How to get a new invitation</p>
          <p>
            Ask your Company Owner or Company Administrator to open <strong>Team Invitations</strong> and click{' '}
            <strong>Resend</strong> on your invitation, or contact HirrApp support for assistance.
          </p>
        </div>

        <div className="flex flex-col sm:flex-row gap-2.5">
          <Link to="/login" className={authStyles.submitButton}>
            Go to Sign In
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
};
