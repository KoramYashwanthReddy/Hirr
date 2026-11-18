import React from 'react';
import { ArrowRight, Check } from 'lucide-react';
import { authStyles } from '../../../auth/styles/auth.styles';

interface Step4Props {
  taxId: string;
  setTaxId: (val: string) => void;
  registrationNumber: string;
  setRegistrationNumber: (val: string) => void;
  onNext: () => void;
  onBack: () => void;
}

export const Step4Verification: React.FC<Step4Props> = ({
  taxId, setTaxId, registrationNumber, setRegistrationNumber, onNext, onBack,
}) => {
  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onNext();
  };

  return (
    <form onSubmit={handleSubmit} className={authStyles.form} noValidate>
      <div className="text-center mb-6">
        <h2 className={authStyles.title}>Trust &amp; verification</h2>
        <p className={authStyles.subtitle}>
          Unlock verified employer badge and automated business registry matching.
        </p>
      </div>

      <div className={authStyles.fieldGroup}>
        <label htmlFor="co-tax-id" className={authStyles.label}>
          Tax ID (EIN / GSTIN / VAT / PAN)
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="co-tax-id"
            type="text"
            placeholder="XX-XXXXXXX or 22AAAAA0000A1Z5"
            value={taxId}
            onChange={(e) => setTaxId(e.target.value)}
            className={authStyles.input}
          />
        </div>
        <p className="text-[11px] text-slate-400 mt-1">
          Encrypted at rest. Used only for corporate legitimacy matching.
        </p>
      </div>

      <div className={authStyles.fieldGroup}>
        <label htmlFor="co-reg-number" className={authStyles.label}>
          Business registration / incorporation number
        </label>
        <div className={authStyles.inputWrapper}>
          <input
            id="co-reg-number"
            type="text"
            placeholder="C12345678 or U72200KA2024PTC123456"
            value={registrationNumber}
            onChange={(e) => setRegistrationNumber(e.target.value)}
            className={authStyles.input}
          />
        </div>
      </div>

      {/* Trust Benefits Box */}
      <div className="rounded-xl border border-blue-100 bg-blue-50/60 p-3.5 text-xs">
        <div className="font-semibold text-blue-900 mb-2">
          Verified Employer Safeguards
        </div>
        <ul className="m-0 flex list-none flex-col gap-1.5 p-0 text-slate-600">
          <li className="flex items-center gap-2">
            <Check size={14} className="text-emerald-600 shrink-0" />
            <span>Verified Employer badge displayed across all active job postings</span>
          </li>
          <li className="flex items-center gap-2">
            <Check size={14} className="text-emerald-600 shrink-0" />
            <span>Prevents fraudulent impostor job listings using your brand name</span>
          </li>
          <li className="flex items-center gap-2">
            <Check size={14} className="text-emerald-600 shrink-0" />
            <span>Full compliance with SOC 2 Type II and regional labor regulations</span>
          </li>
        </ul>
      </div>

      <div className="pt-2 flex flex-col gap-2.5">
        <button type="submit" className={authStyles.submitButton}>
          <span>Continue to Team</span>
          <ArrowRight size={16} />
        </button>

        <button
          type="button"
          onClick={onBack}
          className="text-center text-xs font-medium text-slate-500 hover:text-slate-800 transition-colors"
        >
          &larr; Back to Details
        </button>
      </div>
    </form>
  );
};
