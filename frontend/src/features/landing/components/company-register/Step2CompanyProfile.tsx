import React from 'react';
import { ArrowRight, ArrowLeft, CheckCircle2 } from 'lucide-react';
import { authStyles } from '../../../auth/styles/auth.styles';
import type { DomainCheckResult } from '../../types/company-register.types';

interface Step2Props {
  legalName: string;
  setLegalName: (val: string) => void;
  website: string;
  onCheckDomain: (val: string) => void;
  domainCheck: DomainCheckResult | null;
  industry: string;
  setIndustry: (val: string) => void;
  companySize: string;
  setCompanySize: (val: string) => void;
  location: string;
  setLocation: (val: string) => void;
  onNext: () => void;
  onBack: () => void;
}

export const Step2CompanyProfile: React.FC<Step2Props> = ({
  legalName, setLegalName, website, onCheckDomain,
  domainCheck, industry, setIndustry, companySize,
  setCompanySize, location, setLocation, onNext, onBack,
}) => {
  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!legalName.trim() || !website.trim()) return;
    onNext();
  };

  return (
    <form onSubmit={handleSubmit} className={authStyles.form} noValidate>
      <div className="text-center mb-6">
        <h2 className={authStyles.title}>Company profile</h2>
        <p className={authStyles.subtitle}>
          Establish your legal entity and verify website domain ownership.
        </p>
      </div>

      <div className={authStyles.fieldGroup}>
        <label htmlFor="co-legal-name" className={authStyles.label}>
          Legal company name *
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="co-legal-name"
            type="text"
            required
            placeholder="Acme Corporation, Inc."
            value={legalName}
            onChange={(e) => setLegalName(e.target.value)}
            className={authStyles.input}
          />
        </div>
      </div>

      <div className={authStyles.fieldGroup}>
        <label htmlFor="co-website" className={authStyles.label}>
          Corporate website URL *
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="co-website"
            type="text"
            required
            placeholder="https://acmecorp.com"
            value={website}
            onChange={(e) => onCheckDomain(e.target.value)}
            className={authStyles.input}
          />
        </div>

        {domainCheck && (
          <div
            className={`mt-1.5 flex items-center gap-1.5 text-[11px] font-medium ${
              domainCheck.domainMatched ? 'text-emerald-600' : 'text-amber-600'
            }`}
          >
            <CheckCircle2 size={13} className="shrink-0" />
            <span>
              {domainCheck.domainMatched
                ? `Domain validated: "${domainCheck.websiteDomain}" matches admin email.`
                : `Note: Website "${domainCheck.websiteDomain}" differs from email domain.`}
            </span>
          </div>
        )}
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div className={authStyles.fieldGroup}>
          <label htmlFor="co-industry" className={authStyles.label}>
            Primary industry
          </label>
          <div className={authStyles.inputWrapper}>
            <select
              id="co-industry"
              value={industry}
              onChange={(e) => setIndustry(e.target.value)}
              className={authStyles.input}
            >
              <option value="Technology">Technology &amp; Software</option>
              <option value="Financial Services">Financial Services</option>
              <option value="Healthcare">Healthcare &amp; Life Sciences</option>
              <option value="E-Commerce">E-Commerce &amp; Retail</option>
              <option value="Telecommunications">Telecommunications</option>
              <option value="Consulting">Consulting &amp; Professional</option>
              <option value="Other">Other Industry</option>
            </select>
          </div>
        </div>

        <div className={authStyles.fieldGroup}>
          <label htmlFor="co-size" className={authStyles.label}>
            Organization size
          </label>
          <div className={authStyles.inputWrapper}>
            <select
              id="co-size"
              value={companySize}
              onChange={(e) => setCompanySize(e.target.value)}
              className={authStyles.input}
            >
              <option value="1-10">1 - 10 employees (Seed)</option>
              <option value="11-50">11 - 50 employees (Early Stage)</option>
              <option value="51-200">51 - 200 employees (Growth)</option>
              <option value="201-1000">201 - 1,000 employees</option>
              <option value="1000+">1,000+ employees (Enterprise)</option>
            </select>
          </div>
        </div>
      </div>

      <div className={authStyles.fieldGroup}>
        <label htmlFor="co-location" className={authStyles.label}>
          Headquarters location *
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="co-location"
            type="text"
            required
            placeholder="San Francisco, CA, United States"
            value={location}
            onChange={(e) => setLocation(e.target.value)}
            className={authStyles.input}
          />
        </div>
      </div>

      <div className="pt-2 flex flex-col gap-2.5">
        <button type="submit" className={authStyles.submitButton}>
          <span>Continue to Details</span>
          <ArrowRight size={16} />
        </button>

        <button
          type="button"
          onClick={onBack}
          className="text-center text-xs font-medium text-slate-500 hover:text-slate-800 transition-colors"
        >
          &larr; Back to Email
        </button>
      </div>
    </form>
  );
};
