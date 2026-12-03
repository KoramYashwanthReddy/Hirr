import React, { useState } from 'react';
import { CalendarPlus } from 'lucide-react';
import type { CreateCampaignPayload } from '../../../api/certification.api';
import type { CampaignType, CertScopeType, OverduePolicy } from '../../../types/certification.types';

interface Props {
  busy: boolean;
  readOnly: boolean;
  onCreate: (p: CreateCampaignPayload) => void;
}

export const CertificationCampaignCreateForm: React.FC<Props> = ({ busy, readOnly, onCreate }) => {
  const [campaignCode, setCampaignCode] = useState('');
  const [title, setTitle] = useState('');
  const [campaignType, setCampaignType] = useState<CampaignType>('PERIODIC');
  const [scopeType, setScopeType] = useState<CertScopeType>('COMPANY');
  const [tenantId, setTenantId] = useState('');
  const [overduePolicy, setOverduePolicy] = useState<OverduePolicy>('ESCALATE');
  const [scheduledStartAt, setScheduledStartAt] = useState(() => new Date().toISOString().slice(0, 16));
  const [dueAt, setDueAt] = useState(() => new Date(Date.now() + 7 * 86400_000).toISOString().slice(0, 16));

  if (readOnly) return null;

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!campaignCode.trim() || !title.trim()) return;
    onCreate({
      campaignCode: campaignCode.trim(),
      title: title.trim(),
      campaignType,
      scopeType,
      tenantId: scopeType === 'PLATFORM' ? undefined : Number(tenantId),
      scheduledStartAt: new Date(scheduledStartAt).toISOString(),
      dueAt: new Date(dueAt).toISOString(),
      overduePolicy,
    });
  };

  return (
    <form onSubmit={handleSubmit} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs space-y-3 text-xs">
      <div className="flex items-center gap-2">
        <CalendarPlus className="h-4 w-4 text-blue-600" />
        <h2 className="text-sm font-semibold text-slate-900">Create Access Certification Campaign</h2>
      </div>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <input type="text" required value={campaignCode} onChange={(e) => setCampaignCode(e.target.value)} placeholder="Campaign Code (e.g. CERT-Q4)" aria-label="Campaign Code" className="rounded-xl border border-slate-200 px-3 py-1.5 font-mono" />
        <input type="text" required value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Campaign Title *" aria-label="Campaign Title" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        <select value={campaignType} onChange={(e) => setCampaignType(e.target.value as CampaignType)} aria-label="Campaign Type" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
          <option value="PERIODIC">PERIODIC</option>
          <option value="IDENTITY">IDENTITY</option>
          <option value="ROLE">ROLE</option>
          <option value="PERMISSION">PERMISSION</option>
          <option value="PRIVILEGED_ACCESS">PRIVILEGED_ACCESS</option>
          <option value="ORGANIZATIONAL">ORGANIZATIONAL</option>
        </select>
        <select value={scopeType} onChange={(e) => setScopeType(e.target.value as CertScopeType)} aria-label="Campaign Scope" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
          <option value="COMPANY">COMPANY</option>
          <option value="DEPARTMENT">DEPARTMENT</option>
          <option value="WORKSPACE">WORKSPACE</option>
          <option value="PLATFORM">PLATFORM</option>
        </select>
      </div>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5 items-end">
        <input type="number" min={1} disabled={scopeType === 'PLATFORM'} required={scopeType !== 'PLATFORM'} value={tenantId} onChange={(e) => setTenantId(e.target.value)} placeholder="Tenant ID" aria-label="Campaign Tenant ID" className="rounded-xl border border-slate-200 px-3 py-1.5 disabled:bg-slate-100" />
        <select value={overduePolicy} onChange={(e) => setOverduePolicy(e.target.value as OverduePolicy)} aria-label="Overdue Policy" className="rounded-xl border border-slate-200 bg-white px-3 py-1.5">
          <option value="ESCALATE">ESCALATE</option>
          <option value="REVOKE_FAIL_CLOSED">REVOKE_FAIL_CLOSED</option>
          <option value="BLOCK_RETENTION">BLOCK_RETENTION</option>
        </select>
        <input type="datetime-local" required value={scheduledStartAt} onChange={(e) => setScheduledStartAt(e.target.value)} aria-label="Scheduled Start" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        <input type="datetime-local" required value={dueAt} onChange={(e) => setDueAt(e.target.value)} aria-label="Due Date" className="rounded-xl border border-slate-200 px-3 py-1.5" />
        <button type="submit" disabled={busy} className="rounded-xl bg-blue-600 px-4 py-2 font-semibold text-white hover:bg-blue-700 disabled:opacity-50">Create Campaign</button>
      </div>
    </form>
  );
};
