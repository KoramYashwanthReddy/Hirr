import React, { useState } from 'react';
import { SupportKpiGrid, SupportShell } from '../../common';
import { useSupportAdmin } from '../hooks/useSupportAdmin';
import { SupportAdminCreateModal } from '../components/SupportAdminCreateModal';
import { SupportAdminTablesSection } from '../components/SupportAdminTablesSection';
import { SupportAdminTab } from '../types/support-admin.types';

const ADMIN_TABS: Array<{ id: SupportAdminTab; label: string }> = [
  { id: 'teams', label: 'Teams' },
  { id: 'queues', label: 'Queues' },
  { id: 'categories', label: 'Categories' },
  { id: 'priorities', label: 'Priorities' },
  { id: 'lifecycle', label: 'Lifecycle' },
  { id: 'sla', label: 'SLA Policies' },
  { id: 'routing', label: 'Routing Rules' },
  { id: 'saved-replies', label: 'Saved Replies' },
  { id: 'audit', label: 'Audit Trail' },
];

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
          { id: 'teams', label: 'Support Teams', value: vm.teams.length, subtitle: `${vm.memberCount} enrolled personnel`, valueColor: '#10b981' },
          { id: 'queues', label: 'Queues & SLA', value: `${vm.queues.length} / ${vm.slaPolicies.length}`, subtitle: 'Queues & SLA policies', valueColor: '#38bdf8' },
          { id: 'cats', label: 'Categories & Rules', value: `${vm.categories.length} / ${vm.routingRules.length}`, subtitle: 'Taxonomy & routing rules', valueColor: '#fbbf24' },
          { id: 'replies', label: 'Saved Replies', value: vm.savedReplies.length, subtitle: `${vm.auditTrail.length} audit events`, valueColor: '#c084fc' },
        ]}
      />
      <div className="ticket-tabs" role="tablist" aria-label="Support Admin Governance Tabs">
        {ADMIN_TABS.map((t) => (
          <button key={t.id} type="button" role="tab" aria-selected={vm.activeTab === t.id} className={`ticket-tab-btn${vm.activeTab === t.id ? ' active' : ''}`} onClick={() => vm.setActiveTab(t.id)}>
            {t.label}
          </button>
        ))}
      </div>
      <SupportAdminTablesSection
        activeTab={vm.activeTab}
        teams={vm.teams}
        queues={vm.queues}
        categories={vm.categories}
        priorities={vm.priorities}
        statuses={vm.statuses}
        slaPolicies={vm.slaPolicies}
        routingRules={vm.routingRules}
        savedReplies={vm.savedReplies}
        auditTrail={vm.auditTrail}
        isLoading={vm.isLoading}
        error={vm.error}
        correlationId={vm.correlationId}
        onRefresh={vm.refresh}
        onOpenCreate={setCreateMode}
        onToggleTeam={vm.toggleTeamStatus}
        onToggleCategory={vm.toggleCategoryStatus}
        onToggleSla={vm.toggleSlaPolicy}
        onToggleReply={vm.toggleSavedReply}
      />
      <SupportAdminCreateModal mode={createMode} onClose={() => setCreateMode(null)} onSuccess={() => void vm.refresh()} />
    </SupportShell>
  );
};
