import React, { useState } from 'react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import {
  CompanyJobDetailView,
  CompanyJobFormModal,
  CompanyJobsToolbar,
  CompanyStateBanner,
} from '../../common/components';
import { CompanyJobsKpiStrip } from '../../common/components/jobs/CompanyJobsKpiStrip';
import { CompanyJobsEnterpriseBoard } from '../../common/components/jobs/CompanyJobsEnterpriseBoard';
import { CompanyJobDto } from '../../common/types/company-jobs.types';
import { useCompanyJobs } from '../hooks/useCompanyJobs';

export const OwnerJobsSection: React.FC = () => {
  const jobs = useCompanyJobs();
  const [viewMode, setViewMode] = useState<'table' | 'cards'>('table');
  const [detailTab, setDetailTab] = useState<'overview' | 'pipeline'>('overview');

  const openJobWithTab = (job: CompanyJobDto, tab: 'overview' | 'pipeline' = 'overview') => {
    setDetailTab(tab);
    void jobs.openDetail(job);
  };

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

  const expiringCount = jobs.dashboard?.expiringSoonJobs?.length ?? jobs.stats?.expiringSoonJobs ?? 0;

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
          initialTab={detailTab}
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
      <CompanyJobsKpiStrip stats={jobs.stats} />

      {expiringCount > 0 && (
        <div className="px-4 py-2.5 rounded-xl border border-amber-300 bg-amber-50 text-xs text-amber-800">
          {expiringCount} job requisition(s) are expiring soon. Review and extend or close them from the detail view.
        </div>
      )}

      <CompanyJobsToolbar
        search={jobs.query.search || ''}
        status={jobs.query.status || ''}
        department={jobs.query.department || ''}
        location={jobs.query.location || ''}
        sort={jobs.query.sort || 'recent'}
        departments={jobs.departments}
        viewMode={viewMode}
        onViewModeChange={setViewMode}
        onSearchChange={(search) => jobs.setQuery((q) => ({ ...q, search, page: 0 }))}
        onStatusChange={(status) => jobs.setQuery((q) => ({ ...q, status, page: 0 }))}
        onDepartmentChange={(department) => jobs.setQuery((q) => ({ ...q, department, page: 0 }))}
        onLocationChange={(location) => jobs.setQuery((q) => ({ ...q, location, page: 0 }))}
        onSortChange={(sort) => jobs.setQuery((q) => ({ ...q, sort, page: 0 }))}
        onRefresh={() => void jobs.reload()}
        onCreateClick={() => jobs.setModalJob(null)}
      />

      {jobs.actionMessage && <p className="text-xs font-medium text-[#2563EB]">{jobs.actionMessage}</p>}

      <CompanyJobsEnterpriseBoard
        jobs={jobs.pageData.content}
        viewMode={viewMode}
        onOpenDetail={openJobWithTab}
        onEdit={(j) => jobs.setModalJob(j)}
      />

      {jobs.pageData.totalPages > 1 && (
        <div className="flex items-center justify-between text-xs text-slate-500">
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
