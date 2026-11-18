import React from 'react';
import { ArrowLeft, Loader2, ShieldCheck, Building2, User, Users } from 'lucide-react';
import { authStyles } from '../../../auth/styles/auth.styles';
import type { TeamInviteItem } from '../../types/company-register.types';

interface Step6Props {
  firstName: string;
  lastName: string;
  workEmail: string;
  legalName: string;
  website: string;
  industry: string;
  companySize: string;
  location: string;
  displayName: string;
  companyType: string;
  taxId: string;
  teamInvites: TeamInviteItem[];
  termsAccepted: boolean;
  setTermsAccepted: (val: boolean) => void;
  loading: boolean;
  onSubmit: (e: React.FormEvent) => void;
  onBack: () => void;
}

export const Step6ReviewSubmit: React.FC<Step6Props> = ({
  firstName, lastName, workEmail, legalName, website,
  industry, companySize, location, displayName, companyType,
  taxId, teamInvites, termsAccepted, setTermsAccepted,
  loading, onSubmit, onBack,
}) => {
  return (
    <form onSubmit={onSubmit} className={authStyles.form} noValidate>
      <div className="text-center mb-6">
        <h2 className={authStyles.title}>Review &amp; confirm</h2>
        <p className={authStyles.subtitle}>
          Verify your organization setup before provisioning your workspace.
        </p>
      </div>

      <div className="flex flex-col gap-3">
        {/* Admin Box */}
        <div className="rounded-xl border border-slate-200 bg-slate-50/50 p-3.5 text-xs">
          <div className="flex items-center gap-2 font-bold text-slate-800 mb-1.5">
            <User size={14} className="text-blue-600" />
            <span>Workspace Administrator</span>
          </div>
          <div className="grid grid-cols-2 gap-2 text-slate-600">
            <div>
              <span className="text-slate-400">Name:</span>{' '}
              <strong className="text-slate-900">{firstName} {lastName}</strong>
            </div>
            <div>
              <span className="text-slate-400">Email:</span>{' '}
              <strong className="text-slate-900">{workEmail}</strong>
            </div>
          </div>
        </div>

        {/* Company Box */}
        <div className="rounded-xl border border-slate-200 bg-slate-50/50 p-3.5 text-xs">
          <div className="flex items-center gap-2 font-bold text-slate-800 mb-1.5">
            <Building2 size={14} className="text-blue-600" />
            <span>Company Details</span>
          </div>
          <div className="grid grid-cols-2 gap-2 text-slate-600">
            <div>
              <span className="text-slate-400">Legal Name:</span>{' '}
              <strong className="text-slate-900">{legalName}</strong>
            </div>
            <div>
              <span className="text-slate-400">Brand:</span>{' '}
              <strong className="text-slate-900">{displayName || legalName}</strong>
            </div>
            <div>
              <span className="text-slate-400">Website:</span>{' '}
              <strong className="text-slate-900">{website}</strong>
            </div>
            <div>
              <span className="text-slate-400">Type:</span>{' '}
              <strong className="text-slate-900">{companyType}</strong>
            </div>
            <div>
              <span className="text-slate-400">Scale:</span>{' '}
              <strong className="text-slate-900">{industry} ({companySize})</strong>
            </div>
            <div>
              <span className="text-slate-400">HQ:</span>{' '}
              <strong className="text-slate-900">{location}</strong>
            </div>
          </div>
        </div>

        {/* Team & Verification Box */}
        <div className="rounded-xl border border-slate-200 bg-slate-50/50 p-3.5 text-xs">
          <div className="flex items-center gap-2 font-bold text-slate-800 mb-1.5">
            <Users size={14} className="text-blue-600" />
            <span>Governance &amp; Seats</span>
          </div>
          <div className="grid grid-cols-2 gap-2 text-slate-600">
            <div>
              <span className="text-slate-400">Tax ID:</span>{' '}
              <strong className="text-slate-900">{taxId ? 'Encrypted' : 'Pending'}</strong>
            </div>
            <div>
              <span className="text-slate-400">Team Invites:</span>{' '}
              <strong className="text-slate-900">{teamInvites.length} queued</strong>
            </div>
          </div>
        </div>

        {/* Terms Checkbox */}
        <div className="rounded-xl border border-slate-200 p-3">
          <label className={authStyles.checkboxLabel}>
            <input
              type="checkbox"
              required
              checked={termsAccepted}
              onChange={(e) => setTermsAccepted(e.target.checked)}
              className={authStyles.checkbox}
            />
            <span className="text-[11px] leading-relaxed text-slate-600">
              I accept the <a href="/terms" target="_blank" rel="noreferrer" className="text-blue-600 font-semibold hover:underline">Subscription Terms</a> &amp; <a href="/privacy" target="_blank" rel="noreferrer" className="text-blue-600 font-semibold hover:underline">Privacy Policy</a>.
            </span>
          </label>
        </div>
      </div>

      <div className="pt-2 flex flex-col gap-2.5">
        <button
          type="submit"
          disabled={loading || !termsAccepted}
          className={authStyles.submitButton}
        >
          {loading ? (
            <>
              <Loader2 size={16} className="animate-spin" />
              <span>Provisioning Workspace...</span>
            </>
          ) : (
            <>
              <ShieldCheck size={16} className="text-emerald-400" />
              <span>Create Organization Workspace</span>
            </>
          )}
        </button>

        <button
          type="button"
          onClick={onBack}
          disabled={loading}
          className="text-center text-xs font-medium text-slate-500 hover:text-slate-800 disabled:opacity-50 transition-colors"
        >
          &larr; Back to Team
        </button>
      </div>
    </form>
  );
};
