import { useCallback, useEffect, useState } from 'react';
import { CompanyApiError } from '../../common/types/company-common.types';
import { TeamAssigneeOption } from '../../common/components';
import { companyJobFormsApi, ScreeningFormDto, ScreeningQuestionField } from '../../common/api/company-job-forms.api';
import { companyJobsApi } from '../../common/api/company-jobs.api';
import { CompanyJobDashboardDto, CompanyJobDto, CompanyJobPage, CompanyJobQuery, CompanyJobStatsDto, JobActivityDto, JobFormConfigDto, JobLifecycleAction } from '../../common/types/company-jobs.types';
import { ownerOrganizationApi } from '../api/owner-organization.api';

export function useCompanyJobs() {
  const [query, setQuery] = useState<CompanyJobQuery>({ search: '', status: '', department: '', location: '', sort: 'recent', page: 0, size: 10 });
  const [pageData, setPageData] = useState<CompanyJobPage>({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 1 });
  const [stats, setStats] = useState<CompanyJobStatsDto | null>(null);
  const [dashboard, setDashboard] = useState<CompanyJobDashboardDto | null>(null);
  const [formConfig, setFormConfig] = useState<JobFormConfigDto | null>(null);
  const [formTemplates, setFormTemplates] = useState<ScreeningFormDto[]>([]);
  const [departments, setDepartments] = useState<string[]>([]);
  const [teamMembers, setTeamMembers] = useState<TeamAssigneeOption[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [selectedJob, setSelectedJob] = useState<CompanyJobDto | null>(null);
  const [activity, setActivity] = useState<JobActivityDto[]>([]);
  const [jobForm, setJobForm] = useState<Record<string, unknown> | null>(null);
  const [jobApplications, setJobApplications] = useState<Array<Record<string, unknown>>>([]);
  const [shareUrl, setShareUrl] = useState<string | null>(null);
  const [busyAction, setBusyAction] = useState<string | null>(null);
  const [actionMessage, setActionMessage] = useState<string | null>(null);
  const [modalJob, setModalJob] = useState<CompanyJobDto | null | undefined>(undefined);
  const [formError, setFormError] = useState<string | null>(null);

  const loadJobsAndStats = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [jobsRes, statsRes, dashRes] = await Promise.allSettled([companyJobsApi.list(query), companyJobsApi.getStats(), companyJobsApi.getDashboardSummary()]);
      if (jobsRes.status === 'rejected') throw jobsRes.reason;
      setPageData(jobsRes.value);
      if (statsRes.status === 'fulfilled') setStats(statsRes.value);
      if (dashRes.status === 'fulfilled') setDashboard(dashRes.value);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  }, [query]);

  useEffect(() => { void loadJobsAndStats(); }, [loadJobsAndStats]);

  useEffect(() => {
    void Promise.allSettled([companyJobsApi.getFormConfig(), companyJobFormsApi.getTemplates(), ownerOrganizationApi.getDepartments(), ownerOrganizationApi.getTeamMembers()]).then(([cfg, tpl, d, t]) => {
      if (cfg.status === 'fulfilled') setFormConfig(cfg.value);
      if (tpl.status === 'fulfilled') setFormTemplates(tpl.value);
      if (d.status === 'fulfilled') setDepartments(d.value.map((x) => x.name).filter(Boolean));
      if (t.status === 'fulfilled') setTeamMembers(t.value.filter((m) => m.userId != null).map((m) => ({ userId: m.userId as number, label: `${m.name || m.email || `User #${m.userId}`}${m.role ? ` (${m.role})` : ''}` })));
    });
  }, []);

  const openDetail = async (job: CompanyJobDto) => {
    setSelectedJob(job); setShareUrl(null); setJobForm(null); setJobApplications([]);
    const [fresh, act, form, apps] = await Promise.allSettled([companyJobsApi.getById(job.id), companyJobsApi.getActivity(job.id), companyJobsApi.getJobForm(job.id), companyJobsApi.getJobApplications(job.id)]);
    if (fresh.status === 'fulfilled') setSelectedJob(fresh.value);
    setActivity(act.status === 'fulfilled' ? act.value : []);
    if (form.status === 'fulfilled') setJobForm(form.value);
    if (apps.status === 'fulfilled') setJobApplications(apps.value);
  };

  const saveScreeningQuestions = async (jobId: number, title: string, existingFormId: number | undefined, fields: ScreeningQuestionField[]) => {
    setBusyAction('form');
    try {
      const saved = existingFormId != null ? await companyJobFormsApi.updateDraft(existingFormId, fields) : await companyJobFormsApi.createForm(jobId, { name: `${title} — Application Form`, fields });
      if (saved.id) await companyJobFormsApi.publish(saved.id);
      setJobForm(await companyJobsApi.getJobForm(jobId));
      setActionMessage('Screening questions saved and published.');
    } catch (err) {
      setActionMessage((err as CompanyApiError)?.message || 'Unable to save screening questions.');
    } finally {
      setBusyAction(null);
    }
  };

  const submitForm = async (payload: Partial<CompanyJobDto>, screeningQuestions: ScreeningQuestionField[]) => {
    setBusyAction('save'); setFormError(null);
    try {
      const savedJob = modalJob ? await companyJobsApi.update(modalJob.id, payload) : await companyJobsApi.create(payload);
      if (screeningQuestions.length > 0 && savedJob?.id) {
        const existingId = modalJob && typeof jobForm?.id === 'number' ? jobForm.id : undefined;
        await saveScreeningQuestions(savedJob.id, savedJob.title || payload.title || 'Job', existingId, screeningQuestions);
      }
      if (selectedJob?.id === savedJob.id) setSelectedJob(savedJob);
      setActionMessage(modalJob ? 'Job posting updated.' : 'Job posting created.');
      setModalJob(undefined);
      await loadJobsAndStats();
    } catch (err) {
      setFormError((err as CompanyApiError)?.message || 'Unable to save job posting.');
    } finally {
      setBusyAction(null);
    }
  };

  const runAction = async (key: string, fn: () => Promise<CompanyJobDto | void>, successMsg: string) => {
    setBusyAction(key); setActionMessage(null);
    try {
      const updated = await fn();
      if (updated && selectedJob?.id === updated.id) { setSelectedJob(updated); setActivity(await companyJobsApi.getActivity(updated.id)); }
      setActionMessage(successMsg);
      await loadJobsAndStats();
    } catch (err) {
      setActionMessage((err as CompanyApiError)?.message || 'Action failed.');
    } finally {
      setBusyAction(null);
    }
  };

  return {
    query, setQuery, pageData, stats, dashboard, formConfig, formTemplates, departments, teamMembers, loading, error, reload: loadJobsAndStats,
    selectedJob, setSelectedJob, activity, jobForm, jobApplications, shareUrl, busyAction, actionMessage, modalJob, setModalJob, formError,
    openDetail, submitForm, saveScreeningQuestions,
    publishScreeningForm: (formId: number) => runAction('form', async () => { await companyJobFormsApi.publish(formId); if (selectedJob) setJobForm(await companyJobsApi.getJobForm(selectedJob.id)); }, 'Screening form published.'),
    handleLifecycle: (id: number, action: JobLifecycleAction, notes?: string) => runAction(action, () => companyJobsApi.runLifecycle(id, action, { notes, reason: notes, version: selectedJob?.version }), `Job action "${action}" completed.`),
    handleDelete: (id: number) => runAction('delete', async () => { await companyJobsApi.remove(id); setSelectedJob(null); }, 'Job posting deleted.'),
    handleShare: async (id: number) => { setBusyAction('share'); try { const r = await companyJobsApi.share(id); setShareUrl(String(r.shareUrl || r.url || JSON.stringify(r))); } catch (e) { setActionMessage((e as CompanyApiError)?.message || 'Unable to generate share link.'); } finally { setBusyAction(null); } },
    assignRecruiter: (id: number, userId: number) => runAction('recruiter', () => companyJobsApi.assignRecruiter(id, userId), 'Recruiter assigned.'),
    assignHiringManager: (id: number, userId: number) => runAction('hm', () => companyJobsApi.assignHiringManager(id, userId), 'Hiring Manager assigned.'),
  };
}
