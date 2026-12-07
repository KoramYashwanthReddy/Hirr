import React from 'react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import {
  CompanyDataTable,
  CompanyJobDetailView,
  CompanyJobFormModal,
  CompanyJobsToolbar,
  CompanyStatGrid,
  CompanyStateBanner,
} from '../../common/components';
import { CompanyJobDto } from '../../common/types/company-jobs.types';
import { useCompanyJobs } from '../hooks/useCompanyJobs';

export const OwnerJobsSection: React.FC = () => {
  const jobs = useCompanyJobs();

  if (jobs.loading && jobs.pageData.content.length === 0) {
    return <CompanyStateBanner variant="loading" title="Loading Company Job Postings" />;
  }
  if (jobs.error) {
    return (
      <CompanyStateBanner
        variant={jobs.error.status === 403 ? 'forbidden' : 'error'}
        title={jobs.error.status === 403 ? 'Jobs Access Restricted' : 'Unable to load job postings'}
        message={jobs.error.message}
        correlationId={jobs.error.correlationId}
        onRetry={jobs.reload}
      />
    );
  }

  const s = jobs.stats;
  const statItems = s
    ? [
        { label: 'Total Jobs', value: s.totalJobs ?? 0, helper: s.planName || undefined },
        { label: 'Active', value: s.activeJobs ?? 0 },
        { label: 'Draft / Pending', value: (s.draftJobs ?? 0) + (s.pendingApprovalJobs ?? 0) },
        { label: 'Total Applicants', value: s.totalApplicants ?? 0, helper: s.quotaLimit != null ? `Quota ${s.quotaUsed ?? 0}/${s.quotaLimit}` : undefined },
      ]
    : [];
  const expiringCount = jobs.dashboard?.expiringSoonJobs?.length ?? s?.expiringSoonJobs ?? 0;

  if (jobs.selectedJob) {
    return (
      <>
        {jobs.actionMessage && <p className="mb-3 text-xs font-medium text-[#2563EB]">{jobs.actionMessage}</p>}
        <CompanyJobDetailView
          job={jobs.selectedJob}
          activity={jobs.activity}
          jobForm={jobs.jobForm}
          formTemplates={jobs.formTemplates}
          jobApplications={jobs.jobApplications}
          teamMembers={jobs.teamMembers}
          busyAction={jobs.busyAction}
          shareUrl={jobs.shareUrl}
          onBack={() => jobs.setSelectedJob(null)}
          onEdit={(j) => jobs.setModalJob(j)}
          onSaveQuestions={jobs.saveScreeningQuestions}
          onPublishForm={jobs.publishScreeningForm}
          onLifecycle={jobs.handleLifecycle}
          onDelete={jobs.handleDelete}
          onAssignRecruiter={jobs.assignRecruiter}
          onAssignHiringManager={jobs.assignHiringManager}
          onShare={jobs.handleShare}
        />
        <CompanyJobFormModal
          open={jobs.modalJob !== undefined}
          initialJob={jobs.modalJob ?? null}
          formConfig={jobs.formConfig}
          templates={jobs.formTemplates}
          departments={jobs.departments}
          submitting={jobs.busyAction === 'save'}
          errorMessage={jobs.formError}
          onClose={() => jobs.setModalJob(undefined)}
          onSubmit={jobs.submitForm}
        />
      </>
    );
  }

  return (
    <section aria-labelledby="owner-jobs-heading" className="space-y-5">
      <h2 id="owner-jobs-heading" className="sr-only">Company Job Postings</h2>
      {statItems.length > 0 && <CompanyStatGrid items={statItems} />}

      {expiringCount > 0 && (
        <div className="px-4 py-2.5 rounded-lg border border-amber-300 bg-amber-50 dark:border-amber-800 dark:bg-amber-950/40 text-xs text-amber-800 dark:text-amber-300">
          {expiringCount} job requisition(s) are expiring soon. Review and extend or close them from the detail drawer.
        </div>
      )}

      <CompanyJobsToolbar
        search={jobs.query.search || ''}
        status={jobs.query.status || ''}
        department={jobs.query.department || ''}
        location={jobs.query.location || ''}
        sort={jobs.query.sort || 'recent'}
        departments={jobs.departments}
        onSearchChange={(search) => jobs.setQuery((q) => ({ ...q, search, page: 0 }))}
        onStatusChange={(status) => jobs.setQuery((q) => ({ ...q, status, page: 0 }))}
        onDepartmentChange={(department) => jobs.setQuery((q) => ({ ...q, department, page: 0 }))}
        onLocationChange={(location) => jobs.setQuery((q) => ({ ...q, location, page: 0 }))}
        onSortChange={(sort) => jobs.setQuery((q) => ({ ...q, sort, page: 0 }))}
        onRefresh={() => void jobs.reload()}
        onCreateClick={() => jobs.setModalJob(null)}
      />

      {jobs.actionMessage && <p className="text-xs font-medium text-[#2563EB]">{jobs.actionMessage}</p>}

      <CompanyDataTable<CompanyJobDto>
        rows={jobs.pageData.content}
        getRowKey={(r) => r.id}
        emptyTitle="No job postings found"
        emptyMessage="Create a new job posting or adjust your search filters."
        columns={[
          {
            key: 'title',
            header: 'Job Title',
            render: (r) => (
              <button type="button" onClick={() => void jobs.openDetail(r)} className="text-left font-medium text-[#2563EB] hover:underline">
                {r.title}
              </button>
            ),
          },
          { key: 'dept', header: 'Department', render: (r) => r.department || '—' },
          { key: 'loc', header: 'Location / Mode', render: (r) => [r.location, r.workMode].filter(Boolean).join(' · ') || '—' },
          { key: 'apps', header: 'Applicants', render: (r) => String(r.applicationsCount ?? 0) },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status || 'DRAFT'}</span> },
          {
            key: 'actions',
            header: 'Actions',
            render: (r) => (
              <div className="flex gap-2">
                <button type="button" onClick={() => void jobs.openDetail(r)} className="text-xs text-[#2563EB] hover:underline">Manage</button>
                <button type="button" onClick={() => jobs.setModalJob(r)} className="text-xs text-[#71717A] hover:underline">Edit</button>
              </div>
            ),
          },
        ]}
      />

      {jobs.pageData.totalPages > 1 && (
        <div className="flex items-center justify-between text-xs text-[#71717A]">
          <span>Page {jobs.pageData.page + 1} of {jobs.pageData.totalPages} ({jobs.pageData.totalElements} total)</span>
          <div className="flex gap-2">
            <button type="button" disabled={jobs.pageData.page <= 0} onClick={() => jobs.setQuery((q) => ({ ...q, page: (q.page ?? 0) - 1 }))} className={companyRoleStyles.secondaryBtn}>Previous</button>
            <button type="button" disabled={jobs.pageData.page + 1 >= jobs.pageData.totalPages} onClick={() => jobs.setQuery((q) => ({ ...q, page: (q.page ?? 0) + 1 }))} className={companyRoleStyles.secondaryBtn}>Next</button>
          </div>
        </div>
      )}

      <CompanyJobFormModal
        open={jobs.modalJob !== undefined}
        initialJob={jobs.modalJob ?? null}
        formConfig={jobs.formConfig}
        templates={jobs.formTemplates}
        departments={jobs.departments}
        submitting={jobs.busyAction === 'save'}
        errorMessage={jobs.formError}
        onClose={() => jobs.setModalJob(undefined)}
        onSubmit={jobs.submitForm}
      />
    </section>
  );
};
