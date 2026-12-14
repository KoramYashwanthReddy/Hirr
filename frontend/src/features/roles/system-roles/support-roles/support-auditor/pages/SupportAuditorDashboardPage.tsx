import React from 'react';
import { SupportKpiGrid, SupportShell } from '../../common';
import { useSupportAuditor } from '../hooks/useSupportAuditor';
import { SupportAuditorWorkspaceSection } from '../components/SupportAuditorWorkspaceSection';

export const SupportAuditorDashboardPage: React.FC = () => {
  const vm = useSupportAuditor();

  return (
    <SupportShell
      activeNav="auditor"
      roleCode="SUPPORT_AUDITOR"
      badgeText="AU"
      badgeBg="linear-gradient(135deg, #059669, #34d399)"
      title="Support Compliance Auditor Dashboard"
      subtitle="Role: SUPPORT_AUDITOR (Zero-Mutation Compliance)"
      subtitleColor="#34d399"
      pillText="Audit Verification Hub"
      pillBg="rgba(16, 185, 129, 0.2)"
      pillColor="#34d399"
      requiredRoles={['SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'SUPPORT_ADMIN']}
    >
      <SupportKpiGrid
        items={[
          { id: 'runs', label: 'Audit Runs', value: vm.runs.length, subtitle: 'Cryptographic integrity runs', valueColor: '#34d399' },
          { id: 'audits', label: 'Ticket Audits', value: vm.ticketAudits.length, subtitle: 'Immutable event trail', valueColor: '#38bdf8' },
          { id: 'reviews', label: 'Quality Reviews', value: vm.reviews.length, subtitle: 'QA evaluations', valueColor: '#fbbf24' },
          { id: 'total', label: 'Total Audited Events', value: Number(vm.summary.totalEvents ?? vm.ticketAudits.length), subtitle: 'Verified records', valueColor: '#a78bfa' },
        ]}
      />
      <SupportAuditorWorkspaceSection
        runs={vm.runs}
        ticketAudits={vm.ticketAudits}
        reviews={vm.reviews}
        ownershipHistory={vm.ownershipHistory}
        inspectRef={vm.inspectRef}
        isLoading={vm.isLoading}
        error={vm.error}
        correlationId={vm.correlationId}
        onCloseInspect={() => vm.setInspectRef(null)}
        onInspectOwnership={vm.inspectOwnership}
        onRefresh={vm.refresh}
      />
    </SupportShell>
  );
};
