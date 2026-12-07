import React, { useMemo, useState } from 'react';
import { RefreshCw, Search } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { TableColumn } from '../../types/company-common.types';
import { useCompanyResource } from '../../hooks/useCompanyResource';

export interface CompanyResourceListViewProps<T extends Record<string, unknown>> {
  title: string;
  emptyTitle: string;
  emptyMessage: string;
  loader: () => Promise<T[]>;
  columns: TableColumn<T>[];
  getRowKey?: (row: T, index: number) => string | number;
  headerAction?: React.ReactNode;
}

export function CompanyResourceListView<T extends Record<string, unknown>>({
  title,
  emptyTitle,
  emptyMessage,
  loader,
  columns,
  getRowKey,
  headerAction,
}: CompanyResourceListViewProps<T>) {
  const [query, setQuery] = useState('');
  const resource = useCompanyResource(loader, [title]);

  const rows = useMemo(() => {
    const list = resource.data || [];
    const q = query.trim().toLowerCase();
    if (!q) return list;
    return list.filter((r) => JSON.stringify(r).toLowerCase().includes(q));
  }, [resource.data, query]);

  if (resource.loading) return <CompanyStateBanner variant="loading" title={`Loading ${title}`} />;
  if (resource.error) {
    return (
      <CompanyStateBanner
        variant={resource.error.status === 403 ? 'forbidden' : 'error'}
        title={resource.error.status === 403 ? 'Access Restricted' : `Unable to load ${title}`}
        message={resource.error.message}
        correlationId={resource.error.correlationId}
        onRetry={() => void resource.reload()}
      />
    );
  }

  return (
    <section className="space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <h2 className={companyRoleStyles.sectionTitle}>{title}</h2>
        <div className="flex flex-wrap items-center gap-2">
          <div className="relative w-full sm:w-64">
            <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder={`Search ${title.toLowerCase()}...`}
              className={`${companyRoleStyles.input} pl-9`}
              aria-label={`Search ${title}`}
            />
          </div>
          {headerAction}
          <button type="button" onClick={() => void resource.reload()} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className="w-4 h-4" /> Refresh
          </button>
        </div>
      </div>

      <CompanyDataTable<T>
        rows={rows}
        getRowKey={getRowKey || ((r, i) => String(r.id ?? r.interviewId ?? r.applicationId ?? i))}
        emptyTitle={emptyTitle}
        emptyMessage={emptyMessage}
        columns={columns}
      />
    </section>
  );
}
