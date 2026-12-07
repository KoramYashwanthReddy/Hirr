import React, { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CheckCircle2, Save } from 'lucide-react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyNotificationsWorkspace, CompanyProfileSettingsPanel, CompanyStateBanner } from '../../common/components';
import { CompanyResourceListView } from '../../common/components/recruitment/CompanyResourceListView';
import { companyInterviewerApi } from '../../common/api/company-interviewer.api';
import { useCompanyResource } from '../../common/hooks/useCompanyResource';

export type InterviewerSecondaryView = 'evaluations' | 'evaluation-form' | 'candidates' | 'candidate-profile' | 'notifications' | 'profile' | 'settings';

export const InterviewerSecondarySection: React.FC<{ view: InterviewerSecondaryView }> = ({ view }) => {
  const [params] = useSearchParams();
  const interviewId = params.get('interviewId') || params.get('id') || '';
  const [recommendation, setRecommendation] = useState('HIRE');
  const [rating, setRating] = useState('4');
  const [notes, setNotes] = useState('');
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);
  const profile = useCompanyResource(() => companyInterviewerApi.getProfile(), []);

  if (view === 'settings') return <CompanyProfileSettingsPanel />;

  if (view === 'profile') {
    if (profile.loading) return <CompanyStateBanner variant="loading" title="Loading Interviewer Profile" />;
    if (profile.error) return <CompanyStateBanner variant="error" title="Unable to load profile" message={profile.error.message} onRetry={() => void profile.reload()} />;
    const d = profile.data || {};
    return (
      <section className={`${companyRoleStyles.card} space-y-2 text-xs`}>
        <h2 className={companyRoleStyles.sectionTitle}>{String(d.name || d.fullName || 'Interviewer Profile')}</h2>
        <div className="text-[#52525B] dark:text-[#A1A1AA]">{String(d.email || '—')}</div>
      </section>
    );
  }

  if (view === 'notifications') {
    return <CompanyNotificationsWorkspace />;
  }

  if (view === 'evaluation-form') {
    const saveDraft = async () => {
      if (!interviewId) return;
      setBusy(true); setMsg(null);
      try {
        await companyInterviewerApi.saveDraftEvaluation(interviewId, { recommendation, overallRating: Number(rating), feedback: notes });
        setMsg('Evaluation draft saved.');
      } finally { setBusy(false); }
    };
    const submitFinal = async (e: React.FormEvent) => {
      e.preventDefault();
      if (!interviewId) return;
      setBusy(true); setMsg(null);
      try {
        await companyInterviewerApi.submitEvaluation(interviewId, { recommendation, overallRating: Number(rating), feedback: notes });
        setMsg('Evaluation submitted successfully.');
      } finally { setBusy(false); }
    };
    return (
      <form onSubmit={submitFinal} className={`${companyRoleStyles.card} max-w-2xl space-y-4`}>
        <h2 className={companyRoleStyles.sectionTitle}>Interview Evaluation {interviewId ? `#${interviewId}` : ''}</h2>
        {msg && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700">{msg}</div>}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-medium mb-1">Recommendation</label>
            <select value={recommendation} onChange={(e) => setRecommendation(e.target.value)} className={companyRoleStyles.input}>
              <option value="STRONG_HIRE">Strong Hire</option>
              <option value="HIRE">Hire</option>
              <option value="NO_HIRE">No Hire</option>
              <option value="STRONG_NO_HIRE">Strong No Hire</option>
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium mb-1">Overall Rating (1–5)</label>
            <input type="number" min={1} max={5} value={rating} onChange={(e) => setRating(e.target.value)} className={companyRoleStyles.input} />
          </div>
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Structured Feedback &amp; Notes</label>
          <textarea rows={5} value={notes} onChange={(e) => setNotes(e.target.value)} required className={companyRoleStyles.input} placeholder="Document technical depth, problem solving, and communication..." />
        </div>
        <div className="flex gap-2">
          <button type="button" disabled={busy || !interviewId} onClick={() => void saveDraft()} className={companyRoleStyles.secondaryBtn}><Save className="w-4 h-4" /> Save Draft</button>
          <button type="submit" disabled={busy || !interviewId} className={companyRoleStyles.primaryBtn}><CheckCircle2 className="w-4 h-4" /> Submit Evaluation</button>
        </div>
      </form>
    );
  }

  if (view === 'candidates' || view === 'candidate-profile') {
    return (
      <CompanyResourceListView
        title="Assigned Candidates"
        emptyTitle="No candidates"
        emptyMessage="Candidates assigned to your interview panels will appear here."
        loader={() => companyInterviewerApi.getCandidates()}
        columns={[
          { key: 'name', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.name || r.fullName || 'Candidate')}</span> },
          { key: 'email', header: 'Email', render: (r) => String(r.email || '—') },
          { key: 'stage', header: 'Stage', render: (r) => <span className={companyRoleStyles.badge}>{String(r.stage || r.status || 'INTERVIEW')}</span> },
        ]}
      />
    );
  }

  return (
    <CompanyResourceListView
      title="Interview Evaluations"
      emptyTitle="No evaluations"
      emptyMessage="Pending and submitted interview scorecards will appear here."
      loader={() => companyInterviewerApi.getEvaluations('all')}
      columns={[
        { key: 'cand', header: 'Candidate', render: (r) => <span className="font-medium">{String(r.candidateName || 'Candidate')}</span> },
        { key: 'job', header: 'Position', render: (r) => String(r.jobTitle || '—') },
        { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || 'PENDING')}</span> },
        { key: 'act', header: 'Action', render: (r) => <Link to={`/app/interviewer/evaluation-form/?interviewId=${r.interviewId ?? r.id}`} className={companyRoleStyles.secondaryBtn}>Open</Link> },
      ]}
    />
  );
};
