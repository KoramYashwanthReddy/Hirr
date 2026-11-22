import React from 'react';

interface Props {
  audience: string;
  quotas: {
    jobPostings: number;
    recruiterSeats: number;
    resumeViews: number;
    unlimitedJobs: boolean;
    unlimitedSeats: boolean;
    unlimitedViews: boolean;
  };
  features: string[];
  onUpdateQuotas: (quotas: any) => void;
  onToggleFeature: (featureKey: string) => void;
}

export const PlanWizardStep3Quotas: React.FC<Props> = ({
  audience, quotas, features, onUpdateQuotas, onToggleFeature,
}) => {
  const featureList = [
    { key: 'jobs.create', label: 'Job Creation & Publishing', desc: 'Post and syndicate active openings' },
    { key: 'applications.review', label: 'Candidate Pipeline Review', desc: 'Standardized ATS stages' },
    { key: 'interviews.scheduling', label: '1-on-1 Interview Scheduling', desc: 'Automated calendar invites' },
    { key: 'interviews.scorecards', label: 'Structured Scorecards & Rubrics', desc: 'Bias-resistant candidate evaluations' },
    { key: 'integrations.webhooks', label: 'Enterprise Webhook Streams', desc: 'Outbound real-time ATS events' },
    { key: 'platform.api_access', label: 'REST API Access', desc: 'Token-based automated hiring integrations' },
    { key: 'integrations.custom_branding', label: 'Custom Whitelabel Career Portal', desc: 'Company domain & theme branding' },
    { key: 'ai.voice_screen', label: 'AI Autonomous Voice Screening', desc: 'Automated first-round phone screens' },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h3 className="text-sm font-bold text-slate-800">Resource Quotas & Platform Capabilities</h3>
        <p className="text-xs text-slate-500 mt-0.5">Set hard entitlement ceilings and toggle enabled system features.</p>
      </div>

      {audience === 'COMPANY' && (
        <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-200/80 space-y-3">
          <p className="text-[11px] font-mono uppercase text-slate-700 font-bold">Employer Workspace Quotas</p>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label className="text-[11px] font-semibold text-slate-600 block mb-1">Active Job Openings</label>
              <div className="flex items-center gap-2">
                <input
                  type="number"
                  min="1"
                  disabled={quotas.unlimitedJobs}
                  value={quotas.jobPostings}
                  onChange={(e) => onUpdateQuotas({ ...quotas, jobPostings: Number(e.target.value) })}
                  className="w-full px-2.5 py-1.5 text-xs rounded-lg border border-slate-200 disabled:bg-slate-100"
                />
                <label className="flex items-center gap-1 text-[11px] text-slate-500 whitespace-nowrap cursor-pointer">
                  <input
                    type="checkbox"
                    checked={quotas.unlimitedJobs}
                    onChange={(e) => onUpdateQuotas({ ...quotas, unlimitedJobs: e.target.checked })}
                  />
                  <span>Unlimited</span>
                </label>
              </div>
            </div>

            <div>
              <label className="text-[11px] font-semibold text-slate-600 block mb-1">Recruiter Team Seats</label>
              <div className="flex items-center gap-2">
                <input
                  type="number"
                  min="1"
                  disabled={quotas.unlimitedSeats}
                  value={quotas.recruiterSeats}
                  onChange={(e) => onUpdateQuotas({ ...quotas, recruiterSeats: Number(e.target.value) })}
                  className="w-full px-2.5 py-1.5 text-xs rounded-lg border border-slate-200 disabled:bg-slate-100"
                />
                <label className="flex items-center gap-1 text-[11px] text-slate-500 whitespace-nowrap cursor-pointer">
                  <input
                    type="checkbox"
                    checked={quotas.unlimitedSeats}
                    onChange={(e) => onUpdateQuotas({ ...quotas, unlimitedSeats: e.target.checked })}
                  />
                  <span>Unlimited</span>
                </label>
              </div>
            </div>

            <div>
              <label className="text-[11px] font-semibold text-slate-600 block mb-1">Resume Views / Month</label>
              <div className="flex items-center gap-2">
                <input
                  type="number"
                  min="10"
                  disabled={quotas.unlimitedViews}
                  value={quotas.resumeViews}
                  onChange={(e) => onUpdateQuotas({ ...quotas, resumeViews: Number(e.target.value) })}
                  className="w-full px-2.5 py-1.5 text-xs rounded-lg border border-slate-200 disabled:bg-slate-100"
                />
                <label className="flex items-center gap-1 text-[11px] text-slate-500 whitespace-nowrap cursor-pointer">
                  <input
                    type="checkbox"
                    checked={quotas.unlimitedViews}
                    onChange={(e) => onUpdateQuotas({ ...quotas, unlimitedViews: e.target.checked })}
                  />
                  <span>Unlimited</span>
                </label>
              </div>
            </div>
          </div>
        </div>
      )}

      <div>
        <p className="text-[11px] font-mono uppercase text-slate-700 font-bold mb-2">Entitled Feature Flags</p>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
          {featureList.map((f) => {
            const checked = features.includes(f.key);
            return (
              <label
                key={f.key}
                className={`p-2.5 rounded-xl border flex items-start gap-2.5 cursor-pointer transition-colors ${
                  checked ? 'bg-blue-50/50 border-blue-400' : 'bg-white border-slate-200 hover:bg-slate-50'
                }`}
              >
                <input
                  type="checkbox"
                  checked={checked}
                  onChange={() => onToggleFeature(f.key)}
                  className="mt-0.5 rounded text-blue-600 focus:ring-0"
                />
                <div>
                  <p className="text-xs font-bold text-slate-800">{f.label}</p>
                  <p className="text-[10px] text-slate-500">{f.desc}</p>
                </div>
              </label>
            );
          })}
        </div>
      </div>
    </div>
  );
};
