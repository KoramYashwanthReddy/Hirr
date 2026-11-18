import React from 'react';
import { ArrowRight } from 'lucide-react';
import { authStyles } from '../../../auth/styles/auth.styles';

interface Step3Props {
  displayName: string;
  setDisplayName: (val: string) => void;
  companyType: string;
  setCompanyType: (val: string) => void;
  description: string;
  setDescription: (val: string) => void;
  onNext: () => void;
  onBack: () => void;
}

export const Step3Details: React.FC<Step3Props> = ({
  displayName, setDisplayName, companyType, setCompanyType,
  description, setDescription, onNext, onBack,
}) => {
  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onNext();
  };

  return (
    <form onSubmit={handleSubmit} className={authStyles.form} noValidate>
      <div className="text-center mb-6">
        <h2 className={authStyles.title}>Branding &amp; details</h2>
        <p className={authStyles.subtitle}>
          Configure how your company appears to candidates and hiring managers.
        </p>
      </div>

      <div className={authStyles.fieldGroup}>
        <label htmlFor="co-display-name" className={authStyles.label}>
          Display name / brand
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="co-display-name"
            type="text"
            placeholder="Acme Labs"
            value={displayName}
            onChange={(e) => setDisplayName(e.target.value)}
            className={authStyles.input}
          />
        </div>
        <p className="text-[11px] text-slate-400 mt-1">
          The public brand name displayed on job cards and email notifications.
        </p>
      </div>

      <div className={authStyles.fieldGroup}>
        <label htmlFor="co-entity-type" className={authStyles.label}>
          Corporate entity type
        </label>
        <div className={authStyles.inputWrapper}>
          <select
            id="co-entity-type"
            value={companyType}
            onChange={(e) => setCompanyType(e.target.value)}
            className={authStyles.input}
          >
            <option value="Private Corporation">Private Corporation (LLC / Inc / Ltd / Pvt)</option>
            <option value="Public Corporation">Public Enterprise (NASDAQ / NYSE / LSE / NSE)</option>
            <option value="Talent & Staffing Agency">Talent Acquisition &amp; Staffing Agency</option>
            <option value="Venture / Startup Incubator">Venture Capital / Portfolio Incubator</option>
            <option value="Non-Profit / Higher Ed">Non-Profit / Research / Higher Education</option>
            <option value="Public Sector">Government / Public Sector</option>
          </select>
        </div>
      </div>

      <div className={authStyles.fieldGroup}>
        <label htmlFor="co-description" className={authStyles.label}>
          Company bio &amp; talent mission
        </label>
        <div className={authStyles.inputWrapper}>
          <textarea
            id="co-description"
            rows={3}
            placeholder="Brief overview of your company mission, tech stack, and hiring culture..."
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="w-full px-3 sm:px-3.5 py-2 sm:py-2.5 text-base sm:text-sm bg-white border border-slate-200 rounded-xl text-slate-900 placeholder:text-slate-400 focus:outline-none focus:border-blue-600 focus:ring-4 focus:ring-blue-600/10 hover:border-slate-300 transition-all shadow-2xs resize-none"
          />
        </div>
      </div>

      <div className="pt-2 flex flex-col gap-2.5">
        <button type="submit" className={authStyles.submitButton}>
          <span>Continue to Verification</span>
          <ArrowRight size={16} />
        </button>

        <button
          type="button"
          onClick={onBack}
          className="text-center text-xs font-medium text-slate-500 hover:text-slate-800 transition-colors"
        >
          &larr; Back to Profile
        </button>
      </div>
    </form>
  );
};
