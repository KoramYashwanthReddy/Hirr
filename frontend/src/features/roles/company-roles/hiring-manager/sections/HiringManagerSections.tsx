import React, { useState } from 'react';
import { CheckCircle2, Plus, Send } from 'lucide-react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../../common/components';
import { useCompanyResource } from '../../common/hooks/useCompanyResource';
import { companyHiringManagerApi, RequisitionItem } from '../../common/api/company-hiring-manager.api';

export const HiringManagerDashboardSection: React.FC = () => {
  const dash = useCompanyResource(() => companyHiringManagerApi.getDashboard(), []);
  const reqs = useCompanyResource(() => companyHiringManagerApi.getRequisitions(), []);

  if (dash.loading && reqs.loading) return <CompanyStateBanner variant="loading" title="Loading Hiring Manager Dashboard" />;
  if (dash.error?.status === 403) return <CompanyStateBanner variant="forbidden" title="Access Restricted" message={dash.error.message} />;

  const d = dash.data || {};
  const list = reqs.data || [];

  return (
    <div className="space-y-6">
      <CompanyStatGrid
        items={[
          { label: 'Open Positions', value: Number(d.openPositions ?? d.activeJobs ?? 0), tone: 'blue' },
          { label: 'Pending Decisions', value: Number(d.pendingDecisions ?? d.pendingReviews ?? 0), tone: 'amber' },
          { label: 'Requisitions', value: list.length },
          { label: 'Scheduled Interviews', value: Number(d.scheduledInterviews ?? 0), tone: 'green' },
        ]}
      />
      <section className={companyRoleStyles.card}>
        <h2 className={`${companyRoleStyles.sectionTitle} mb-3`}>Active Requisitions</h2>
        <CompanyDataTable<RequisitionItem>
          rows={list.slice(0, 6)}
          getRowKey={(r) => r.id}
          emptyTitle="No requisitions"
          emptyMessage="Hiring requisitions you create or review will appear here."
          columns={[
            { key: 'title', header: 'Title', render: (r) => <span className="font-medium">{r.title || `Requisition #${r.id}`}</span> },
            { key: 'dept', header: 'Department', render: (r) => r.department || '—' },
            { key: 'hc', header: 'Headcount', render: (r) => r.headcount ?? 1 },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status || 'DRAFT'}</span> },
          ]}
        />
      </section>
    </div>
  );
};

export const HiringManagerRequisitionsSection: React.FC = () => {
  const reqs = useCompanyResource(() => companyHiringManagerApi.getRequisitions(), []);
  const [title, setTitle] = useState('');
  const [department, setDepartment] = useState('');
  const [headcount, setHeadcount] = useState('1');
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);

  const createReq = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;
    setBusy(true);
    setMsg(null);
    try {
      await companyHiringManagerApi.createRequisition({ title: title.trim(), department: department.trim() || undefined, headcount: Number(headcount) || 1 });
      setTitle('');
      setDepartment('');
      setMsg('Requisition created.');
      await reqs.reload();
    } finally {
      setBusy(false);
    }
  };

  const act = async (fn: () => Promise<unknown>, ok: string) => {
    setBusy(true);
    setMsg(null);
    try { await fn(); setMsg(ok); await reqs.reload(); } finally { setBusy(false); }
  };

  if (reqs.loading) return <CompanyStateBanner variant="loading" title="Loading Requisitions" />;
  if (reqs.error) return <CompanyStateBanner variant="error" title="Unable to load requisitions" message={reqs.error.message} onRetry={() => void reqs.reload()} />;

  return (
    <div className="space-y-6">
      <form onSubmit={createReq} className={`${companyRoleStyles.card} grid grid-cols-1 sm:grid-cols-4 gap-3 items-end`}>
        <div>
          <label className="block text-xs font-medium mb-1">Requisition Title *</label>
          <input required value={title} onChange={(e) => setTitle(e.target.value)} placeholder="e.g. Senior Backend Engineer" className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Department</label>
          <input value={department} onChange={(e) => setDepartment(e.target.value)} placeholder="Engineering" className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Headcount</label>
          <input type="number" min={1} value={headcount} onChange={(e) => setHeadcount(e.target.value)} className={companyRoleStyles.input} />
        </div>
        <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}><Plus className="w-4 h-4" /> Create Requisition</button>
      </form>

      {msg && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700">{msg}</div>}

      <CompanyDataTable<RequisitionItem>
        rows={reqs.data || []}
        getRowKey={(r) => r.id}
        emptyTitle="No requisitions"
        emptyMessage="Create a hiring requisition above."
        columns={[
          { key: 'title', header: 'Title', render: (r) => <span className="font-medium">{r.title || `#${r.id}`}</span> },
          { key: 'dept', header: 'Department', render: (r) => r.department || '—' },
          { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status || 'DRAFT'}</span> },
          {
            key: 'actions',
            header: 'Actions',
            render: (r) => (
              <div className="flex flex-wrap gap-1.5">
                {r.status === 'DRAFT' && (
                  <button type="button" disabled={busy} onClick={() => void act(() => companyHiringManagerApi.submitRequisition(r.id), 'Submitted for approval.')} className={companyRoleStyles.secondaryBtn}>
                    <Send className="w-3.5 h-3.5" /> Submit
                  </button>
                )}
                {r.status === 'APPROVED' && (
                  <button type="button" disabled={busy} onClick={() => void act(() => companyHiringManagerApi.convertRequisitionToJob(r.id), 'Converted to job posting.')} className={companyRoleStyles.secondaryBtn}>
                    <CheckCircle2 className="w-3.5 h-3.5 text-[#2563EB]" /> Convert to Job
                  </button>
                )}
              </div>
            ),
          },
        ]}
      />
    </div>
  );
};
