import React, { useEffect, useState } from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { ScreeningFormDto, ScreeningQuestionField } from '../../api/company-job-forms.api';
import { JobActivityDto } from '../../types/company-jobs.types';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { ScreeningQuestionsEditor } from './ScreeningQuestionsEditor';

export const JobApplicationsTab: React.FC<{ rows: Array<Record<string, unknown>> }> = ({ rows }) => {
  const [selected, setSelected] = useState<Record<string, unknown> | null>(null);
  const answers = selected?.formAnswers && typeof selected.formAnswers === 'object'
    ? Object.entries(selected.formAnswers as Record<string, unknown>)
    : [];

  return (
    <div className="space-y-4">
      <CompanyDataTable<Record<string, unknown>>
        rows={rows}
        getRowKey={(r, i) => String(r.id ?? i)}
        emptyTitle="No applications for this job yet"
        emptyMessage="Candidates who apply to this requisition will appear here."
        columns={[
          {
            key: 'name',
            header: 'Candidate',
            render: (r) => (
              <button type="button" onClick={() => setSelected(r)} className="text-left font-medium text-[#2563EB] hover:underline">
                {String(r.candidateName || r.applicantName || r.candidateEmail || `#${r.id ?? ''}`)}
              </button>
            ),
          },
          { key: 'email', header: 'Email', render: (r) => String(r.candidateEmail || r.email || '—') },
          { key: 'score', header: 'Screening', render: (r) => r.screeningScore != null ? `${String(r.screeningScore)}% (${String(r.screeningStatus || '')})` : String(r.screeningStatus || '—') },
          { key: 'stage', header: 'Stage / Status', render: (r) => <span className={companyRoleStyles.badge}>{String(r.status || r.currentStage || 'APPLIED')}</span> },
        ]}
      />
      {selected && (
        <section className={`${companyRoleStyles.card} space-y-3`}>
          <div className={companyRoleStyles.cardHeader}>
            <h4 className={companyRoleStyles.sectionTitle}>Screening Answers — {String(selected.candidateName || selected.candidateEmail || 'Applicant')}</h4>
            <button type="button" onClick={() => setSelected(null)} className={companyRoleStyles.secondaryBtn}>Close</button>
          </div>
          {Boolean(selected.screeningRecommendation) && <p className="text-xs text-[#71717A]">Recommendation: <span className="font-medium text-[#18181B] dark:text-[#F4F4F5]">{String(selected.screeningRecommendation)}</span></p>}
          {answers.length === 0 ? (
            <p className="text-xs text-[#71717A]">No screening question answers submitted for this application.</p>
          ) : (
            <dl className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
              {answers.map(([k, v]) => (
                <div key={k} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A]">
                  <dt className="text-[#71717A]">{k}</dt>
                  <dd className="mt-1 font-medium">{Array.isArray(v) ? v.join(', ') : String(v ?? '—')}</dd>
                </div>
              ))}
            </dl>
          )}
        </section>
      )}
    </div>
  );
};

export const JobFormTab: React.FC<{
  jobId: number;
  jobTitle: string;
  jobForm: Record<string, unknown> | null;
  templates: ScreeningFormDto[];
  saving: boolean;
  onSaveQuestions: (jobId: number, title: string, existingFormId: number | undefined, fields: ScreeningQuestionField[]) => Promise<void>;
  onPublishForm: (formId: number) => Promise<void>;
}> = ({ jobId, jobTitle, jobForm, templates, saving, onSaveQuestions, onPublishForm }) => {
  const [questions, setQuestions] = useState<ScreeningQuestionField[]>([]);
  const formId = typeof jobForm?.id === 'number' ? jobForm.id : undefined;

  useEffect(() => {
    const raw = Array.isArray(jobForm?.fields) ? (jobForm.fields as ScreeningQuestionField[]) : [];
    setQuestions(raw);
  }, [jobForm]);

  return (
    <section className={`${companyRoleStyles.card} space-y-4`}>
      <div className={companyRoleStyles.cardHeader}>
        <div>
          <h3 className={companyRoleStyles.sectionTitle}>{String(jobForm?.name || `${jobTitle} — Screening Questions`)}</h3>
          <p className="text-xs text-[#71717A] mt-0.5">Add, edit, or load screening questions from templates, then save and publish.</p>
        </div>
        {jobForm?.publishedVersion !== undefined && <span className={companyRoleStyles.badge}>Published v{String(jobForm.publishedVersion)}</span>}
      </div>
      <ScreeningQuestionsEditor
        questions={questions}
        templates={templates}
        onChange={setQuestions}
        saving={saving}
        hasFormId={formId !== undefined}
        onSave={() => onSaveQuestions(jobId, jobTitle, formId, questions)}
        onPublish={formId !== undefined ? () => onPublishForm(formId) : undefined}
      />
    </section>
  );
};

export const JobActivityTab: React.FC<{ activity: JobActivityDto[] }> = ({ activity }) => (
  <section className={companyRoleStyles.card}>
    <h3 className={`${companyRoleStyles.sectionTitle} mb-3`}>Activity Timeline</h3>
    {activity.length === 0 ? <p className="text-xs text-[#71717A]">No activity recorded for this job yet.</p> : (
      <ul className="space-y-2">
        {activity.map((item, idx) => (
          <li key={item.id ?? idx} className="p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] text-xs flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
            <div><span className="font-semibold">{item.action || 'UPDATED'}</span><span className="text-[#71717A] ml-2">{item.details || item.actorEmail || item.actorName || ''}</span></div>
            <span className="text-[#71717A] shrink-0">{item.createdAt || ''}</span>
          </li>
        ))}
      </ul>
    )}
  </section>
);
