import React from 'react';
import { PlanAudienceType } from '../../types/system-admin-plan-builder.types';

export interface QuotaEntry {
  key: string;
  label: string;
  tag: string;
  value: number;
  unlimited: boolean;
  presets: Array<{ label: string; value: number }>;
}

export const INITIAL_COMPANY_QUOTAS: QuotaEntry[] = [
  { key: 'active_job_postings', label: 'Active Job Postings', tag: 'Requisitions', value: 0, unlimited: false, presets: [{ label: '5 Jobs', value: 5 }, { label: '15 Jobs', value: 15 }, { label: '25 Jobs', value: 25 }, { label: '50 Jobs', value: 50 }, { label: '100 Jobs', value: 100 }] },
  { key: 'recruiter_seats', label: 'Recruiter Seats', tag: 'Team Size', value: 0, unlimited: false, presets: [{ label: '1 Seat', value: 1 }, { label: '3 Seats', value: 3 }, { label: '5 Seats', value: 5 }, { label: '10 Seats', value: 10 }, { label: '25 Seats', value: 25 }] },
  { key: 'resume_downloads', label: 'Resume Downloads', tag: 'Sourcing', value: 0, unlimited: false, presets: [{ label: '50 / mo', value: 50 }, { label: '100 / mo', value: 100 }, { label: '250 / mo', value: 250 }, { label: '500 / mo', value: 500 }, { label: '1,000 / mo', value: 1000 }] },
  { key: 'interview_schedules', label: 'Interview Schedules', tag: 'Interviews', value: 0, unlimited: false, presets: [{ label: '20 / mo', value: 20 }, { label: '50 / mo', value: 50 }, { label: '100 / mo', value: 100 }, { label: '250 / mo', value: 250 }] },
];

export const INITIAL_CANDIDATE_QUOTAS: QuotaEntry[] = [
  { key: 'monthly_applications', label: 'Monthly Applications', tag: 'Candidate', value: 0, unlimited: false, presets: [{ label: '10 / mo', value: 10 }, { label: '25 / mo', value: 25 }, { label: '50 / mo', value: 50 }, { label: '100 / mo', value: 100 }] },
  { key: 'active_concurrency', label: 'Active Concurrency', tag: 'Pipelines', value: 0, unlimited: false, presets: [{ label: '5 Pipelines', value: 5 }, { label: '15 Pipelines', value: 15 }, { label: '30 Pipelines', value: 30 }] },
  { key: 'ai_resume_scans', label: 'AI Resume Scans', tag: 'AI Insights', value: 0, unlimited: false, presets: [{ label: '3 / mo', value: 3 }, { label: '10 / mo', value: 10 }, { label: '25 / mo', value: 25 }, { label: '50 / mo', value: 50 }] },
  { key: 'recruiter_inmails', label: 'Recruiter InMails', tag: 'Outreach', value: 0, unlimited: false, presets: [{ label: '3 / mo', value: 3 }, { label: '10 / mo', value: 10 }, { label: '25 / mo', value: 25 }] },
];

export interface PlanCreateQuotaSectionProps {
  audience: PlanAudienceType;
  quotas: QuotaEntry[];
  onChangeQuota: (key: string, patch: Partial<QuotaEntry>) => void;
}

export const PlanCreateQuotaSection: React.FC<PlanCreateQuotaSectionProps> = ({ audience, quotas, onChangeQuota }) => (
  <div className="p-4 rounded-2xl border border-slate-200 bg-white space-y-3">
    <div className="flex items-center justify-between gap-2">
      <div>
        <h4 className="text-sm font-bold text-slate-900">Resource Quotas &amp; Limits</h4>
        <p className="text-[11px] text-slate-500">Select preset limits from the dropdowns or configure custom values.</p>
      </div>
      <span className="px-2.5 py-1 rounded-full text-[11px] font-semibold bg-purple-50 text-purple-700 border border-purple-200">
        {audience === 'COMPANY' ? 'Company Quotas' : 'Candidate Quotas'}
      </span>
    </div>

    <div className="grid grid-cols-12 text-[10px] font-bold uppercase tracking-wider text-slate-400 px-2 pb-1 border-b border-slate-100">
      <span className="col-span-4">Resource Limit</span>
      <span className="col-span-4">Preset Tier</span>
      <span className="col-span-4 text-right">Custom / Unlimited</span>
    </div>

    <div className="space-y-2.5">
      {quotas.map((q) => {
        const matchedPreset = q.unlimited ? 'unlimited' : q.presets.some((p) => p.value === q.value) ? String(q.value) : 'custom';
        return (
          <div key={q.key} className="grid grid-cols-12 items-center gap-2 p-2.5 rounded-xl border border-slate-100 hover:border-slate-300 bg-slate-50/40 transition-colors">
            <div className="col-span-12 sm:col-span-4">
              <p className="text-xs font-bold text-slate-900">{q.label}</p>
              <span className="inline-block mt-0.5 px-1.5 py-0.5 rounded bg-slate-100 text-[10px] text-slate-500 font-medium">{q.tag}</span>
            </div>
            <div className="col-span-7 sm:col-span-4">
              <select
                value={matchedPreset}
                onChange={(e) => {
                  const val = e.target.value;
                  if (val === 'unlimited') onChangeQuota(q.key, { unlimited: true });
                  else if (val !== 'custom') onChangeQuota(q.key, { unlimited: false, value: Number(val) });
                }}
                className="w-full rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs hover:border-slate-400 cursor-pointer"
              >
                <option value="custom">Custom Limit...</option>
                {q.presets.map((p) => <option key={p.value} value={String(p.value)}>{p.label}</option>)}
                <option value="unlimited">Unlimited</option>
              </select>
            </div>
            <div className="col-span-5 sm:col-span-4 flex items-center justify-end gap-2">
              <input
                type="number"
                min={0}
                disabled={q.unlimited}
                value={q.unlimited ? '' : q.value}
                placeholder={q.unlimited ? '∞' : '0'}
                onChange={(e) => onChangeQuota(q.key, { value: Number(e.target.value || 0), unlimited: false })}
                className="w-16 rounded-lg border border-slate-200 bg-white px-2 py-1 text-center font-mono text-xs disabled:bg-slate-100"
              />
              <label className="flex items-center gap-1 text-[11px] text-slate-600 cursor-pointer">
                <input type="checkbox" checked={q.unlimited} onChange={(e) => onChangeQuota(q.key, { unlimited: e.target.checked })} className="accent-blue-600 cursor-pointer" />
                Unlimited
              </label>
            </div>
          </div>
        );
      })}
    </div>
  </div>
);
