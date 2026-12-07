import React, { useState } from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useSupportAdmin } from '../hooks/useSupportAdmin';
import { SupportAdminCreateModal } from '../components/SupportAdminCreateModal';
import { SupportAdminTab } from '../types/support-admin.types';

export const SupportAdminDashboardPage: React.FC = () => {
  const vm = useSupportAdmin();
  const [createMode, setCreateMode] = useState<SupportAdminTab | null>(null);

  return (
    <SupportShell
      activeNav="admin"
      roleCode="SUPPORT_ADMIN"
      badgeText="SA"
      badgeBg="linear-gradient(135deg, #059669, #10b981)"
      title="Support Administration & Governance"
      subtitle="Role: SUPPORT_ADMIN (Platform Support Management)"
      subtitleColor="#10b981"
      pillText="Platform Governance"
      pillBg="rgba(16, 185, 129, 0.2)"
      pillColor="#10b981"
      requiredRoles={['SUPPORT_ADMIN']}
    >
      <SupportKpiGrid
        items={[
          { id: 'teams', label: 'Active Support Teams', value: vm.teams.length, subtitle: 'Operational support squads', valueColor: '#10b981' },
          { id: 'members', label: 'Support Personnel', value: vm.memberCount, subtitle: 'Enrolled staff members', valueColor: '#38bdf8' },
          { id: 'cats', label: 'Active Categories', value: vm.categories.length, subtitle: 'Taxonomy classification schemas', valueColor: '#fbbf24' },
          { id: 'pris', label: 'Priority Rules', value: vm.priorities.length, subtitle: 'Active SLA triage rules', valueColor: '#c084fc' },
        ]}
      />
      <div className="ticket-tabs" role="tablist" aria-label="Support Admin Governance Tabs">
        {(['teams', 'categories', 'priorities', 'lifecycle'] as SupportAdminTab[]).map((tab) => (
          <button key={tab} type="button" role="tab" aria-selected={vm.activeTab === tab} className={`ticket-tab-btn${vm.activeTab === tab ? ' active' : ''}`} onClick={() => vm.setActiveTab(tab)}>
            {tab === 'teams' ? 'Support Teams' : tab === 'categories' ? 'Categories & Taxonomies' : tab === 'priorities' ? 'Priority & Severities' : 'Lifecycle & Statuses'}
          </button>
        ))}
      </div>
      <section className="ticket-card" aria-label="Governance Configuration">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>{vm.activeTab.toUpperCase()} Governance</h2>
          <div style={{ display: 'flex', gap: 8 }}>
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.refresh()}>Refresh</button>
            <button type="button" className="ticket-btn ticket-btn-primary" style={{ background: '#059669' }} onClick={() => setCreateMode(vm.activeTab)}>+ Add {vm.activeTab.slice(0, -1)}</button>
          </div>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.activeTab === 'teams' && (
          <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>ID</th><th>Team Name</th><th>Scope</th><th>Status</th><th>Actions</th></tr></thead><tbody>
            {vm.teams.map((t) => <tr key={String(t.id)}><td><span className="ref-code">#{t.id}</span></td><td>{t.name}</td><td>{t.scopeType || 'GLOBAL'}</td><td><SupportStatusBadge value={t.status || 'ACTIVE'} /></td><td><button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.toggleTeamStatus(t)}>Toggle Status</button></td></tr>)}
          </tbody></table></div>
        )}
        {!vm.isLoading && !vm.error && vm.activeTab === 'categories' && (
          <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Code</th><th>Display Name</th><th>Order</th><th>Status</th><th>Actions</th></tr></thead><tbody>
            {vm.categories.map((c) => <tr key={String(c.id)}><td><span className="ref-code">{c.code}</span></td><td>{c.displayName || c.name}</td><td>{c.displayOrder ?? 0}</td><td><SupportStatusBadge value={c.active ? 'ACTIVE' : 'CLOSED'} /></td><td><button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.toggleCategoryStatus(c)}>Toggle</button></td></tr>)}
          </tbody></table></div>
        )}
        {!vm.isLoading && !vm.error && vm.activeTab === 'priorities' && (
          <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Code</th><th>Display Name</th><th>First Response</th><th>Resolution</th><th>Status</th></tr></thead><tbody>
            {vm.priorities.map((p, i) => <tr key={String(p.id ?? i)}><td><span className="ref-code">{p.code}</span></td><td>{p.displayName || p.name}</td><td>{p.targetFirstResponseMinutes ?? 0}m</td><td>{p.targetResolutionMinutes ?? 0}m</td><td><SupportStatusBadge value={p.active !== false ? 'ACTIVE' : 'CLOSED'} /></td></tr>)}
          </tbody></table></div>
        )}
        {!vm.isLoading && !vm.error && vm.activeTab === 'lifecycle' && (
          <div className="ticket-table-wrapper"><table className="ticket-table"><thead><tr><th>Code</th><th>Display Name</th><th>Terminal</th><th>Status</th></tr></thead><tbody>
            {vm.statuses.map((s, i) => <tr key={String(s.id ?? i)}><td><span className="ref-code">{s.code}</span></td><td>{s.displayName || s.code}</td><td>{s.terminal ? 'Yes' : 'No'}</td><td><SupportStatusBadge value={s.active !== false ? 'ACTIVE' : 'CLOSED'} /></td></tr>)}
          </tbody></table></div>
        )}
      </section>
      <SupportAdminCreateModal mode={createMode} onClose={() => setCreateMode(null)} onSuccess={() => void vm.refresh()} />
    </SupportShell>
  );
};
