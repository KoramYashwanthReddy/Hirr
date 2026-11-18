import React from 'react';
import { CheckCircle2, ArrowRight, Building2, ShieldCheck } from 'lucide-react';
import { authStyles } from '../../../auth/styles/auth.styles';
import type { CompanyRegistrationResult } from '../../types/company-register.types';

interface SuccessModalProps {
  data: CompanyRegistrationResult;
}

export const CompanyRegisterSuccessModal: React.FC<SuccessModalProps> = ({ data }) => {
  const handleProceed = () => {
    window.location.href = '/onboarding/verification';
  };

  return (
    <div className="text-center py-4">
      <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-full bg-blue-50 text-blue-600 ring-4 ring-blue-50/60">
        <ShieldCheck size={26} />
      </div>

      <div className="inline-flex items-center gap-1.5 rounded-full border border-blue-200 bg-blue-50 px-2.5 py-0.5 font-mono text-[10px] font-bold text-blue-700 uppercase mb-2">
        <ShieldCheck size={12} />
        REGISTRATION SUBMITTED &bull; VERIFICATION REQUIRED
      </div>

      <h2 className={authStyles.title}>
        Registration Received!
      </h2>

      <p className="mt-1 text-xs text-slate-500 max-w-sm mx-auto leading-relaxed">
        {data.companyName ? `Your organization registration for ${data.companyName} has been received.` : 'Your organization workspace registration has been received.'}{' '}
        Before accessing company owner tools and talent pipelines, your business must be reviewed and approved by HirrApp Super Administrators.
      </p>

      <div className="mt-5 mx-auto max-w-sm rounded-xl border border-slate-200 bg-slate-50/60 p-3.5 text-left text-xs space-y-2">
        <div className="flex justify-between py-1 border-b border-slate-200">
          <span className="text-slate-400">Company ID</span>
          <span className="font-mono font-bold text-slate-900">#{data.companyId}</span>
        </div>
        <div className="flex justify-between py-1 border-b border-slate-200">
          <span className="text-slate-400">Compliance Status</span>
          <span className="font-bold text-amber-600 uppercase">
            {data.verificationStatus || 'UNDER_REVIEW'} (Pending Approval)
          </span>
        </div>
        <div className="flex justify-between py-1">
          <span className="text-slate-400">Workspace Access</span>
          <span className="font-bold text-slate-700">
            Locked Until Super Admin Clearance
          </span>
        </div>
      </div>

      <div className="mt-4 p-3 rounded-xl bg-amber-50/70 border border-amber-200/80 text-[11px] text-amber-800 text-left leading-normal">
        <strong>Next Step:</strong> Please proceed to the Verification Center to upload your Certificate of Incorporation, Tax ID, or domain proof so our compliance team can verify and approve your organization.
      </div>

      <div className="mt-6 flex justify-center">
        <button
          type="button"
          onClick={handleProceed}
          className={authStyles.submitButton}
        >
          <ShieldCheck size={16} />
          <span>Proceed to Verification Center</span>
          <ArrowRight size={14} />
        </button>
      </div>
    </div>
  );
};
