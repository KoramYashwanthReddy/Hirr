import React from 'react';
import { CheckCircle, ShieldCheck } from 'lucide-react';
import { RoleActivationPayload } from '../types/onboarding.types';

interface Step4Props {
  formData: RoleActivationPayload;
  targetRole?: string;
  companyName?: string;
}

export const RoleActivationStep4: React.FC<Step4Props> = ({
  formData,
  targetRole = 'RECRUITER',
  companyName = 'Enterprise Workspace',
}) => {
  return (
    <div className="space-y-4">
      <div className="border-b border-slate-100 pb-3">
        <h2 className="text-lg font-bold text-slate-900">4. Review &amp; Activation Confirmation</h2>
        <p className="text-xs text-slate-500">Verify your information before finalizing your role credentials.</p>
      </div>

      <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-4 space-y-3 text-xs">
        <div className="flex items-center justify-between border-b border-slate-200/80 pb-2">
          <span className="text-slate-500">Target Role</span>
          <span className="font-bold text-slate-900 bg-blue-50 text-blue-700 px-2 py-0.5 rounded border border-blue-200">
            {targetRole}
          </span>
        </div>

        <div className="flex items-center justify-between border-b border-slate-200/80 pb-2">
          <span className="text-slate-500">Organization</span>
          <span className="font-semibold text-slate-800">{companyName}</span>
        </div>

        <div className="flex items-center justify-between border-b border-slate-200/80 pb-2">
          <span className="text-slate-500">Legal Name</span>
          <span className="font-semibold text-slate-800">{formData.firstName} {formData.lastName}</span>
        </div>

        <div className="flex items-center justify-between border-b border-slate-200/80 pb-2">
          <span className="text-slate-500">Corporate Title</span>
          <span className="font-semibold text-slate-800">{formData.jobTitle || 'N/A'}</span>
        </div>

        <div className="flex items-center justify-between">
          <span className="text-slate-500">Department</span>
          <span className="font-semibold text-slate-800">{formData.department || 'General'}</span>
        </div>
      </div>

      <div className="flex items-start gap-2.5 p-3 rounded-lg bg-emerald-50/80 border border-emerald-200/60 text-emerald-800 text-xs">
        <ShieldCheck className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
        <span>
          By activating, you agree to comply with your organization’s role policies, NDA agreements, and SOC-2 data governance standards.
        </span>
      </div>
    </div>
  );
};
