import React from 'react';
import { SupportStateView, SupportStatusBadge } from '../../common';
import {
  SupportAdminGenericRow,
  SupportAdminTab,
  SupportCategoryRecord,
  SupportPriorityRecord,
  SupportStatusRecord,
  SupportTeamRecord,
} from '../types/support-admin.types';

interface Props {
  activeTab: SupportAdminTab;
  teams: SupportTeamRecord[];
  queues: SupportAdminGenericRow[];
  categories: SupportCategoryRecord[];
  priorities: SupportPriorityRecord[];
  statuses: SupportStatusRecord[];
  slaPolicies: SupportAdminGenericRow[];
  routingRules: SupportAdminGenericRow[];
  savedReplies: SupportAdminGenericRow[];
  auditTrail: SupportAdminGenericRow[];
  isLoading: boolean;
  error: string | null;
  correlationId: string | null;
  onRefresh: () => Promise<void>;
  onOpenCreate: (tab: SupportAdminTab) => void;
  onToggleTeam: (t: SupportTeamRecord) => Promise<void>;
  onToggleCategory: (c: SupportCategoryRecord) => Promise<void>;
  onToggleSla: (p: SupportAdminGenericRow) => Promise<void>;
  onToggleReply: (r: SupportAdminGenericRow) => Promise<void>;
}

const CREATABLE_TABS: SupportAdminTab[] = ['teams', 'categories', 'priorities', 'lifecycle'];

export const SupportAdminTablesSection: React.FC<Props> = ({
  activeTab, teams, queues, categories, priorities, statuses,
  slaPolicies, routingRules, savedReplies, auditTrail,
  isLoading, error, correlationId, onRefresh, onOpenCreate,
  onToggleTeam, onToggleCategory, onToggleSla, onToggleReply,
}) => (
  <section className="ticket-card" aria-label="Governance Configuration">
    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
      <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>{activeTab.replace('-', ' ').toUpperCase()} Governance</h2>
      <div style={{ display: 'flex', gap: 8 }}>
        <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void onRefresh()}>Refresh</button>
        {CREATABLE_TABS.includes(activeTab) && (
          <button type="button" className="ticket-btn ticket-btn-primary" style={{ background: '#059669' }} onClick={() => onOpenCreate(activeTab)}>
            + Add {activeTab.slice(0, -1)}
          </button>
        )}
      </div>
    </div>

    <SupportStateView isLoading={isLoading} error={error} correlationId={correlationId} onRetry={() => void onRefresh()} />

    {!isLoading && !error && activeTab === 'teams' && (
      <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>ID</th><th>Team Name</th><th>Scope</th><th>Status</th><th>Actions</th></tr></thead><tbody>
        {teams.map((t) => <tr key={String(t.id)}><td><span className="ref-code">#{t.id}</span></td><td>{t.name}</td><td>{t.scopeType || 'GLOBAL'}</td><td><SupportStatusBadge value={t.status || 'ACTIVE'} /></td><td><button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void onToggleTeam(t)}>Toggle Status</button></td></tr>)}
      </tbody></table></div>
    )}

    {!isLoading && !error && activeTab === 'queues' && (
      <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Queue</th><th>Active Tickets</th><th>Members</th><th>Status</th></tr></thead><tbody>
        {queues.map((q, i) => <tr key={String(q.id ?? i)}><td>{String(q.name || 'Queue')}</td><td>{Number(q.activeTicketCount ?? 0)}</td><td>{Number(q.memberCount ?? 0)}</td><td><SupportStatusBadge value={q.enabled === false ? 'INACTIVE' : 'ACTIVE'} /></td></tr>)}
      </tbody></table></div>
    )}

    {!isLoading && !error && activeTab === 'categories' && (
      <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Code</th><th>Display Name</th><th>Order</th><th>Status</th><th>Actions</th></tr></thead><tbody>
        {categories.map((c) => <tr key={String(c.id)}><td><span className="ref-code">{c.code}</span></td><td>{c.displayName || c.name}</td><td>{c.displayOrder ?? 0}</td><td><SupportStatusBadge value={c.active ? 'ACTIVE' : 'CLOSED'} /></td><td><button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void onToggleCategory(c)}>Toggle</button></td></tr>)}
      </tbody></table></div>
    )}

    {!isLoading && !error && activeTab === 'priorities' && (
      <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Code</th><th>Display Name</th><th>First Response</th><th>Resolution</th><th>Status</th></tr></thead><tbody>
        {priorities.map((p, i) => <tr key={String(p.id ?? i)}><td><span className="ref-code">{p.code}</span></td><td>{p.displayName || p.name}</td><td>{p.targetFirstResponseMinutes ?? 0}m</td><td>{p.targetResolutionMinutes ?? 0}m</td><td><SupportStatusBadge value={p.active !== false ? 'ACTIVE' : 'CLOSED'} /></td></tr>)}
      </tbody></table></div>
    )}

    {!isLoading && !error && activeTab === 'lifecycle' && (
      <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Code</th><th>Display Name</th><th>Terminal</th><th>Status</th></tr></thead><tbody>
        {statuses.map((s, i) => <tr key={String(s.id ?? i)}><td><span className="ref-code">{s.code}</span></td><td>{s.displayName || s.code}</td><td>{s.terminal ? 'Yes' : 'No'}</td><td><SupportStatusBadge value={s.active !== false ? 'ACTIVE' : 'CLOSED'} /></td></tr>)}
      </tbody></table></div>
    )}

    {!isLoading && !error && activeTab === 'sla' && (
      <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Policy</th><th>First Response</th><th>Resolution</th><th>Status</th><th>Action</th></tr></thead><tbody>
        {slaPolicies.map((p, i) => <tr key={String(p.policyId ?? p.id ?? i)}><td>{String(p.name || p.code || 'SLA Policy')}</td><td>{String(p.targetFirstResponseMinutes ?? '—')}m</td><td>{String(p.targetResolutionMinutes ?? '—')}m</td><td><SupportStatusBadge value={String(p.status || (p.active ? 'ACTIVE' : 'INACTIVE'))} /></td><td><button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void onToggleSla(p)}>Toggle</button></td></tr>)}
      </tbody></table></div>
    )}

    {!isLoading && !error && activeTab === 'routing' && (
      <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Rule</th><th>Target Queue / Priority</th><th>Status</th></tr></thead><tbody>
        {routingRules.map((r, i) => <tr key={String(r.id ?? i)}><td>{String(r.name || r.code || `Rule #${i + 1}`)}</td><td>{String(r.targetQueueName || r.priorityTier || '—')}</td><td><SupportStatusBadge value={r.enabled === false ? 'INACTIVE' : 'ACTIVE'} /></td></tr>)}
      </tbody></table></div>
    )}

    {!isLoading && !error && activeTab === 'saved-replies' && (
      <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Title</th><th>Category</th><th>Status</th><th>Action</th></tr></thead><tbody>
        {savedReplies.map((r, i) => <tr key={String(r.templateId ?? r.id ?? i)}><td>{String(r.title || r.name || 'Saved Reply')}</td><td>{String(r.category || 'GENERAL')}</td><td><SupportStatusBadge value={r.archived ? 'ARCHIVED' : 'ACTIVE'} /></td><td><button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void onToggleReply(r)}>{r.archived ? 'Restore' : 'Archive'}</button></td></tr>)}
      </tbody></table></div>
    )}

    {!isLoading && !error && activeTab === 'audit' && (
      <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Action</th><th>Actor</th><th>Timestamp</th></tr></thead><tbody>
        {auditTrail.map((a, i) => <tr key={String(a.id ?? i)}><td>{String(a.action || a.eventType || 'EVENT')}</td><td>{String(a.actorEmail || a.performedBy || 'System')}</td><td>{String(a.createdAt || a.timestamp || '—')}</td></tr>)}
      </tbody></table></div>
    )}
  </section>
);
