import React from 'react';
import { SupportKpiGrid, SupportShell } from '../../common';
import { useSupportLead } from '../hooks/useSupportLead';
import { SupportLeadQueueSection } from '../components/SupportLeadQueueSection';

export const SupportLeadDashboardPage: React.FC = () => {
  const vm = useSupportLead();

  return (
    <SupportShell
      activeNav="support-lead"
      roleCode="SUPPORT_LEAD"
      badgeText="SL"
      badgeBg="linear-gradient(135deg, #d97706, #fbbf24)"
      title="Support Lead Dashboard"
      subtitle="Role: SUPPORT_LEAD (Team & Queue Oversight)"
      subtitleColor="#fbbf24"
      pillText="Lead Oversight Hub"
      pillBg="rgba(251, 191, 36, 0.2)"
      pillColor="#fbbf24"
      requiredRoles={['SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN']}
    >
      <SupportKpiGrid
        items={[
          { id: 'queues', label: 'Active Queues', value: vm.queues.length, subtitle: 'Configured operational queues', valueColor: '#fbbf24' },
          { id: 'tickets', label: 'Active Tickets', value: vm.tickets.length, subtitle: 'Across monitored queues', valueColor: '#38bdf8' },
          { id: 'agents', label: 'Eligible Agents', value: vm.eligibleAgents.length, subtitle: 'For selected queue', valueColor: '#34d399' },
        ]}
      />
      <SupportLeadQueueSection
        queues={vm.queues}
        tickets={vm.tickets}
        selectedQueueId={vm.selectedQueueId}
        eligibleAgents={vm.eligibleAgents}
        isLoading={vm.isLoading}
        error={vm.error}
        correlationId={vm.correlationId}
        feedback={vm.feedback}
        onSelectQueue={vm.setSelectedQueueId}
        onRefresh={vm.refresh}
        onReassign={vm.reassignTicket}
      />
    </SupportShell>
  );
};
