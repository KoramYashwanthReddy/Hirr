import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Pencil, Plus, RefreshCw, Search, Trash2 } from 'lucide-react';
import { companyRoleStyles } from '../../common/styles/company-roles.styles';
import { CompanyDataTable, CompanyStatGrid, CompanyStateBanner } from '../../common/components';
import {
  companyDepartmentsApi,
  DepartmentHeadCandidate,
  DepartmentItem,
  DepartmentPayload,
  DepartmentStatus,
  DepartmentSummary,
} from '../../common/api/company-departments.api';
import { DepartmentFormModal } from '../../common/components/departments/DepartmentFormModal';
import { KpiMetricItem } from '../../common/types/company-common.types';

export const OwnerDepartmentsSection: React.FC = () => {
  const [departments, setDepartments] = useState<DepartmentItem[]>([]);
  const [summary, setSummary] = useState<DepartmentSummary | null>(null);
  const [candidates, setCandidates] = useState<DepartmentHeadCandidate[]>([]);
  const [statusFilter, setStatusFilter] = useState<'ALL' | DepartmentStatus>('ALL');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<{ status?: number; message: string } | null>(null);
  const [modalTarget, setModalTarget] = useState<DepartmentItem | null | undefined>(undefined);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [list, sum, cands] = await Promise.all([
        companyDepartmentsApi.list(statusFilter === 'ALL' ? undefined : statusFilter),
        companyDepartmentsApi.getSummary(),
        companyDepartmentsApi.getLeadershipCandidates().catch(() => [] as DepartmentHeadCandidate[]),
      ]);
      setDepartments(list);
      setSummary(sum);
      setCandidates(cands);
    } catch (err) {
      const e = err as { status?: number; message?: string };
      setError({ status: e?.status, message: e?.message || 'Unable to load departments.' });
    } finally {
      setLoading(false);
    }
  }, [statusFilter]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return departments;
    return departments.filter(
      (d) =>
        d.name.toLowerCase().includes(q) ||
        d.code.toLowerCase().includes(q) ||
        (d.division || '').toLowerCase().includes(q) ||
        (d.departmentHeadName || '').toLowerCase().includes(q),
    );
  }, [departments, search]);

  const handleSave = async (payload: DepartmentPayload, id?: number) => {
    if (id) await companyDepartmentsApi.update(id, payload);
    else await companyDepartmentsApi.create(payload);
    await loadAll();
  };

  const handleDelete = async (dept: DepartmentItem) => {
    await companyDepartmentsApi.remove(dept.id);
    await loadAll();
  };

  if (loading && departments.length === 0) return <CompanyStateBanner variant="loading" title="Loading Departments" />;
  if (error) {
    return (
      <CompanyStateBanner
        variant={error.status === 403 ? 'forbidden' : 'error'}
        title="Unable to load departments"
        message={error.message}
        onRetry={() => void loadAll()}
      />
    );
  }

  const kpis: KpiMetricItem[] = summary
    ? [
        { label: 'Total Departments', value: summary.totalDepartments, tone: 'blue' },
        { label: 'Active Departments', value: summary.activeDepartments, tone: 'green' },
        { label: 'Total Headcount', value: summary.totalHeadcount, tone: 'default' },
        { label: 'Open Requisitions', value: summary.openRequisitions, tone: 'amber' },
      ]
    : [];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="font-display text-lg font-semibold tracking-tight">Departments &amp; Cost Centers</h2>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">
            Manage organizational departments, hiring quotas, leads, and requisition governance.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button type="button" onClick={() => void loadAll()} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} /> Refresh
          </button>
          <button type="button" onClick={() => setModalTarget(null)} className={companyRoleStyles.primaryBtn}>
            <Plus className="w-4 h-4" /> New Department
          </button>
        </div>
      </div>

      <CompanyStatGrid items={kpis} />

      <div className="flex flex-col sm:flex-row gap-3 justify-between items-stretch sm:items-center">
        <div className="relative flex-1 max-w-sm">
          <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-2.5" />
          <input type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search by name, code, lead..." aria-label="Search departments" className={`${companyRoleStyles.input} pl-9`} />
        </div>
        <div className="flex items-center gap-2 flex-wrap">
          {(['ALL', 'ACTIVE', 'INACTIVE', 'ARCHIVED'] as const).map((st) => (
            <button
              key={st}
              type="button"
              onClick={() => setStatusFilter(st)}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium border cursor-pointer ${
                statusFilter === st ? 'bg-[#2563EB] text-white border-[#2563EB]' : 'bg-white dark:bg-[#18181B] border-[#E4E4E7] dark:border-[#27272A] text-[#52525B] dark:text-[#A1A1AA]'
              }`}
            >
              {st === 'ALL' ? 'All' : st.charAt(0) + st.slice(1).toLowerCase()}
            </button>
          ))}
        </div>
      </div>

      <CompanyDataTable<DepartmentItem>
        rows={filtered}
        getRowKey={(r) => r.id}
        emptyTitle="No departments configured"
        emptyMessage="Create a department with a unique code and lead to organize hiring requisitions."
        emptyActionLabel="New Department"
        onEmptyAction={() => setModalTarget(null)}
        columns={[
          { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-semibold">{r.code}</span> },
          {
            key: 'name',
            header: 'Department',
            render: (r) => (
              <div>
                <div className="font-medium">{r.name}</div>
                <div className="text-xs text-[#71717A]">{[r.division, r.costCenter].filter(Boolean).join(' · ') || 'General'}</div>
              </div>
            ),
          },
          { key: 'head', header: 'Lead', render: (r) => <span className="text-xs">{r.departmentHeadName || 'Unassigned'}</span> },
          {
            key: 'metrics',
            header: 'Headcount / Jobs',
            render: (r) => <span className="text-xs">{r.currentHeadcount ?? 0} members · {r.openJobsCount ?? 0} open</span>,
          },
          { key: 'status', header: 'Status', render: (r) => <span className="text-xs font-medium">{r.status}</span> },
          {
            key: 'actions',
            header: 'Actions',
            render: (r) => (
              <div className="flex items-center gap-1.5">
                <button type="button" onClick={() => setModalTarget(r)} aria-label={`Edit ${r.name}`} className={companyRoleStyles.secondaryBtn}>
                  <Pencil className="w-3.5 h-3.5" />
                </button>
                <button type="button" onClick={() => void handleDelete(r)} aria-label={`Delete ${r.name}`} className="px-2.5 py-1.5 rounded-lg text-xs font-medium border border-red-200 text-red-700 hover:bg-red-50 cursor-pointer">
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            ),
          },
        ]}
      />

      {modalTarget !== undefined && (
        <DepartmentFormModal
          initial={modalTarget}
          candidates={candidates}
          onClose={() => setModalTarget(undefined)}
          onSubmit={handleSave}
        />
      )}
    </div>
  );
};
