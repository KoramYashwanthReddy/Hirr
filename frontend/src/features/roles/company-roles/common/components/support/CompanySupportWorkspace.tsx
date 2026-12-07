import React, { useState } from 'react';
import { AlertCircle, LifeBuoy, Plus, RefreshCw, Search } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStatGrid } from '../metrics/CompanyStatGrid';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { CreateSupportTicketModal } from './CreateSupportTicketModal';
import { SupportTicketDetailModal } from './SupportTicketDetailModal';
import { SupportHelpCenterPanel } from './SupportHelpCenterPanel';
import { SupportPreferencesPanel } from './SupportPreferencesPanel';
import { useCompanySupport } from '../../hooks/useCompanySupport';
import { KpiMetricItem } from '../../types/company-common.types';
import { SupportTicketSummary } from '../../types/company-support.types';

type SupportTab = 'tickets' | 'help-center' | 'preferences';

export const CompanySupportWorkspace: React.FC = () => {
  const sup = useCompanySupport();
  const [tab, setTab] = useState<SupportTab>('tickets');
  const [createOpen, setCreateOpen] = useState(false);

  if (sup.error) {
    const statusOptions = Array.from(new Set(sup.tickets.map((t) => t.status).filter(Boolean)));
  const priorityOptions = sup.guidedConfig?.supportedUrgencies || [];

  return (
      <CompanyStateBanner
        variant={sup.error.status === 403 ? 'forbidden' : 'error'}
        title="Unable to load support portal"
        message={sup.error.message}
        correlationId={sup.error.correlationId}
        onRetry={sup.reload}
      />
    );
  }

  const metrics = sup.dashboard?.metrics;
  const kpiItems: KpiMetricItem[] = metrics
    ? [
        { label: 'Total Requests', value: metrics.totalTickets, tone: 'default' },
        { label: 'Open & In Progress', value: metrics.openTickets + metrics.inProgressTickets, tone: 'blue' },
        { label: 'Awaiting Your Action', value: metrics.awaitingCustomerAction, tone: 'amber' },
        { label: 'Resolved & Closed', value: metrics.resolvedTickets + metrics.closedTickets, tone: 'green' },
      ]
    : [];

  const attention = sup.dashboard?.attentionRequiredTickets || [];

  const statusOptions = Array.from(new Set(sup.tickets.map((t) => t.status).filter(Boolean)));
  const priorityOptions = sup.guidedConfig?.supportedUrgencies || [];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <LifeBuoy className="w-5 h-5 text-[#2563EB]" />
            <h2 className="font-display text-lg font-semibold tracking-tight">Support & Help Center</h2>
            {sup.serviceStatus && (
              <span className={companyRoleStyles.badge}>System: {sup.serviceStatus.overallSystemStatus}</span>
            )}
          </div>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] mt-0.5">
            Submit guided support requests, track live agent conversations, and browse help articles.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button type="button" onClick={sup.reload} className={companyRoleStyles.secondaryBtn}>
            <RefreshCw className="w-4 h-4" /> Refresh
          </button>
          <button type="button" onClick={() => setCreateOpen(true)} className={companyRoleStyles.primaryBtn}>
            <Plus className="w-4 h-4" /> New Support Request
          </button>
        </div>
      </div>

      <CompanyStatGrid items={kpiItems} />

      {attention.length > 0 && (
        <div className="p-4 rounded-xl border border-amber-200 dark:border-amber-900 bg-amber-50/70 dark:bg-amber-950/20 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-2.5 text-xs">
            <AlertCircle className="w-4 h-4 text-amber-600 shrink-0" />
            <span>
              <strong>{attention.length}</strong> support request{attention.length > 1 ? 's' : ''} awaiting your response.
            </span>
          </div>
          <button type="button" onClick={() => sup.openTicket(attention[0])} className={companyRoleStyles.secondaryBtn}>
            Review {attention[0].publicReference}
          </button>
        </div>
      )}

      <div className="border-b border-[#E4E4E7] dark:border-[#27272A] flex gap-6 overflow-x-auto text-sm font-medium">
        {([
          ['tickets', `Support Requests (${sup.tickets.length})`],
          ['help-center', 'Help Center & Status'],
          ['preferences', 'Notification Preferences'],
        ] as const).map(([key, label]) => (
          <button
            key={key}
            type="button"
            onClick={() => setTab(key)}
            className={`pb-3 whitespace-nowrap border-b-2 transition-colors cursor-pointer ${
              tab === key
                ? 'border-[#2563EB] text-[#2563EB]'
                : 'border-transparent text-[#52525B] dark:text-[#A1A1AA] hover:text-[#09090B] dark:hover:text-[#FAFAFA]'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {tab === 'tickets' && (
        <div className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
            <div className="sm:col-span-2 relative">
              <Search className="w-4 h-4 text-[#71717A] absolute left-3 top-2.5" />
              <input
                type="search"
                value={sup.filters.query}
                onChange={(e) => sup.setFilters({ ...sup.filters, query: e.target.value })}
                onKeyDown={(e) => { if (e.key === 'Enter') void sup.reload(); }}
                placeholder="Search by reference or subject..."
                className={`${companyRoleStyles.input} pl-9`}
                aria-label="Search support tickets"
              />
            </div>
            <select
              value={sup.filters.status}
              onChange={(e) => sup.setFilters({ ...sup.filters, status: e.target.value })}
              className={companyRoleStyles.input}
              aria-label="Filter by status"
            >
              <option value="">All Statuses</option>
              {statusOptions.map((st) => (
                <option key={st} value={st}>{st.replace(/_/g, ' ')}</option>
              ))}
            </select>
            <select
              value={sup.filters.priority}
              onChange={(e) => sup.setFilters({ ...sup.filters, priority: e.target.value })}
              className={companyRoleStyles.input}
              aria-label="Filter by priority"
            >
              <option value="">All Priorities</option>
              {priorityOptions.map((p) => (
                <option key={p} value={p}>{p}</option>
              ))}
            </select>
          </div>

          {sup.loading ? (
            <CompanyStateBanner variant="loading" title="Loading Support Tickets" />
          ) : (
            <CompanyDataTable<SupportTicketSummary>
              rows={sup.tickets}
              getRowKey={(r) => r.publicReference || r.id}
              emptyTitle="No support tickets found"
              emptyMessage="Submit a new guided support request whenever your team needs assistance."
              emptyActionLabel="New Support Request"
              onEmptyAction={() => setCreateOpen(true)}
              columns={[
                { key: 'ref', header: 'Reference', render: (r) => <span className="font-mono text-xs text-[#2563EB]">{r.publicReference}</span> },
                {
                  key: 'subject',
                  header: 'Subject & Category',
                  render: (r) => (
                    <div>
                      <div className="font-medium text-sm">{r.subject}</div>
                      <div className="text-xs text-[#71717A]">{r.categoryName || 'General'}{r.subcategoryName ? ` / ${r.subcategoryName}` : ''}</div>
                    </div>
                  ),
                },
                { key: 'priority', header: 'Priority', render: (r) => <span className="text-xs font-medium">{r.priority || 'MEDIUM'}</span> },
                { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status}</span> },
                { key: 'updated', header: 'Updated', render: (r) => <span className="text-xs text-[#71717A]">{r.updatedAt ? new Date(r.updatedAt).toLocaleDateString() : '—'}</span> },
                {
                  key: 'action',
                  header: 'Action',
                  render: (r) => (
                    <button type="button" onClick={() => sup.openTicket(r)} className={companyRoleStyles.secondaryBtn}>
                      Inspect / Reply
                    </button>
                  ),
                },
              ]}
            />
          )}
        </div>
      )}

      {tab === 'help-center' && (
        <SupportHelpCenterPanel
          articles={sup.articles}
          serviceStatus={sup.serviceStatus}
          onSearch={sup.searchArticles}
          onLoadArticle={sup.loadArticleDetail}
        />
      )}

      {tab === 'preferences' && (
        <SupportPreferencesPanel preferences={sup.preferences} onSave={sup.savePreferences} />
      )}

      <CreateSupportTicketModal
        open={createOpen}
        config={sup.guidedConfig}
        onLoadCustomFields={sup.loadCustomFields}
        onSubmit={sup.submitTicket}
        onClose={() => setCreateOpen(false)}
      />

      <SupportTicketDetailModal
        ticket={sup.selectedTicket}
        timeline={sup.timeline}
        messages={sup.messages}
        attachments={sup.attachments}
        feedbackEligibility={sup.feedbackEligibility}
        loading={sup.detailLoading}
        onClose={sup.closeTicket}
        onPostMessage={sup.postMessage}
        onUploadAttachment={sup.uploadAttachment}
        onSubmitFeedback={sup.submitFeedback}
      />
    </div>
  );
};
