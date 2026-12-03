import React, { useState } from 'react';
import { PrivacySummary, PrivacyRequest } from '../../../types/system-admin-security.types';
import { ShieldCheck, UserCheck, Plus, Eye } from 'lucide-react';

interface Props {
  summary: PrivacySummary | null;
  requests: PrivacyRequest[];
  loading: boolean;
  onSubmitRequest: (subject: string, type: string) => Promise<void>;
  onPreviewDeletion: (subject: string) => Promise<any>;
}

export const SecurityPrivacyPanel: React.FC<Props> = ({
  summary,
  requests,
  loading,
  onSubmitRequest,
  onPreviewDeletion,
}) => {
  const [subject, setSubject] = useState('');
  const [type, setType] = useState('ACCESS');
  const [previewResult, setPreviewResult] = useState<any>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!subject) return;
    setSubmitting(true);
    try {
      await onSubmitRequest(subject, type);
      setSubject('');
    } finally {
      setSubmitting(false);
    }
  };

  const handlePreview = async () => {
    if (!subject) return;
    const res = await onPreviewDeletion(subject);
    setPreviewResult(res);
  };

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">PRIVACY HEALTH</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-emerald-600">{summary?.privacyHealthScore ?? 100}%</div>
          <p className="text-xs text-slate-500 mt-1">GDPR / CCPA / DPDP compliant</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">ACTIVE DSARS</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-amber-600">{summary?.pendingPrivacyRequests ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">Subject access &amp; erasure requests</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">COMPLETED REQUESTS</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900">{summary?.completedPrivacyRequests ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">Fulfilled within statutory SLA</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">RETENTION POLICIES</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-purple-600">{summary?.activeRetentionPolicies ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">Automated TTL data lifecycle</p>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2 mb-4">
            <UserCheck className="w-4 h-4 text-blue-600" />
            Data Subject Access Requests (DSAR) Registry
          </h3>
          <div className="divide-y divide-slate-100 text-xs">
            {requests.length === 0 ? (
              <p className="py-6 text-center text-slate-400">No active DSAR requests.</p>
            ) : (
              requests.map((r) => (
                <div key={r.requestId} className="py-3 flex items-center justify-between">
                  <div>
                    <div className="font-bold text-slate-900">{r.subjectIdentifier}</div>
                    <div className="text-[11px] text-slate-500">Type: {r.requestType} • Submitted: {new Date(r.submittedAt).toLocaleDateString()}</div>
                  </div>
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700 border border-blue-200">
                    {r.status}
                  </span>
                </div>
              ))
            )}
          </div>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6">
          <h3 className="text-sm font-bold text-slate-900 flex items-center gap-2 mb-4">
            <Plus className="w-4 h-4 text-emerald-600" />
            Submit Subject Request
          </h3>
          <form onSubmit={handleSubmit} className="space-y-4 text-xs">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Subject Email / ID</label>
              <input
                type="text"
                required
                value={subject}
                onChange={(e) => setSubject(e.target.value)}
                placeholder="user@example.com"
                className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50"
              />
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Request Type</label>
              <select
                value={type}
                onChange={(e) => setType(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-slate-50"
              >
                <option value="ACCESS">ACCESS (Export Data)</option>
                <option value="ERASURE">ERASURE (Right to be Forgotten)</option>
                <option value="RECTIFICATION">RECTIFICATION (Data Correction)</option>
              </select>
            </div>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={handlePreview}
                className="flex-1 py-2 rounded-xl font-semibold border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 transition-colors cursor-pointer"
              >
                Preview Impact
              </button>
              <button
                type="submit"
                disabled={submitting}
                className="flex-1 py-2 rounded-xl font-bold bg-blue-600 hover:bg-blue-700 text-white transition-colors cursor-pointer"
              >
                {submitting ? '...' : 'Submit'}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
};
