import React, { useState } from 'react';
import { AlertTriangle, Check, Search } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import {
  ActivityFilterOptions,
  IntegrationActivityLog,
  IntegrationHealthAlert,
} from '../../types/company-integrations.types';

export interface IntegrationActivityPanelProps {
  activities: IntegrationActivityLog[];
  alerts: IntegrationHealthAlert[];
  filterOptions: ActivityFilterOptions;
  onSearch: (category: string, outcome: string, query: string) => Promise<void>;
  onAckAlert: (alertId: string) => Promise<void>;
}

export const IntegrationActivityPanel: React.FC<IntegrationActivityPanelProps> = ({
  activities,
  alerts,
  filterOptions,
  onSearch,
  onAckAlert,
}) => {
  const [category, setCategory] = useState('');
  const [outcome, setOutcome] = useState('');
  const [query, setQuery] = useState('');

  const handleSearch = async (e: React.FormEvent) => {
    e.preventDefault();
    await onSearch(category, outcome, query);
  };

  return (
    <div className="space-y-5">
      {alerts.length > 0 && (
        <div className="space-y-2">
          {alerts.map((al) => (
            <div key={al.alertId} className="p-3.5 rounded-xl border border-amber-200 dark:border-amber-900 bg-amber-50/70 dark:bg-amber-950/20 flex items-center justify-between gap-3 text-xs">
              <div className="flex items-center gap-2">
                <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0" />
                <span><strong>{al.title || al.severity}:</strong> {al.message}</span>
              </div>
              {!al.acknowledged && (
                <button type="button" onClick={() => onAckAlert(al.alertId)} className={companyRoleStyles.secondaryBtn}>
                  <Check className="w-3.5 h-3.5" /> Acknowledge
                </button>
              )}
            </div>
          ))}
        </div>
      )}

      <form onSubmit={handleSearch} className="grid grid-cols-1 sm:grid-cols-4 gap-3">
        <div className="sm:col-span-2 relative">
          <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-2.5" />
          <input type="search" value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search integration logs..." className={`${companyRoleStyles.input} pl-9`} />
        </div>
        <select value={category} onChange={(e) => setCategory(e.target.value)} className={companyRoleStyles.input}>
          <option value="">All Categories</option>
          {(filterOptions.categories || []).map((c) => <option key={c} value={c}>{c}</option>)}
        </select>
        <div className="flex gap-2">
          <select value={outcome} onChange={(e) => setOutcome(e.target.value)} className={companyRoleStyles.input}>
            <option value="">All Outcomes</option>
            {(filterOptions.outcomes || []).map((o) => <option key={o} value={o}>{o}</option>)}
          </select>
          <button type="submit" className={companyRoleStyles.primaryBtn}>Filter</button>
        </div>
      </form>

      <CompanyDataTable<IntegrationActivityLog>
        rows={activities}
        getRowKey={(r, i) => String(r.id ?? r.eventId ?? i)}
        emptyTitle="No integration activity found"
        emptyMessage="Integration syncs, validations, and API key events will appear here."
        columns={[
          { key: 'action', header: 'Event', render: (r) => <span className="font-medium">{r.action || r.category || 'EVENT'}</span> },
          { key: 'desc', header: 'Description', render: (r) => <span className="text-xs">{r.description || '—'}</span> },
          { key: 'outcome', header: 'Outcome', render: (r) => <span className={companyRoleStyles.badge}>{r.outcome || 'OK'}</span> },
          { key: 'time', header: 'Time', render: (r) => <span className="text-xs text-[#71717A]">{r.timestamp || r.createdAt || '—'}</span> },
        ]}
      />
    </div>
  );
};
