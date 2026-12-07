import React from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { useQualityAuditor } from '../hooks/useQualityAuditor';

export const SupportQualityAuditorDashboardPage: React.FC = () => {
  const vm = useQualityAuditor();

  return (
    <SupportShell
      activeNav="auditor"
      roleCode="SUPPORT_QUALITY_AUDITOR"
      badgeText="QA"
      badgeBg="linear-gradient(135deg, #059669, #34d399)"
      title="Support Quality Auditor Dashboard"
      subtitle="Role: SUPPORT_QUALITY_AUDITOR (Zero-Mutation Compliance & QA)"
      subtitleColor="#34d399"
      pillText="Audit Verification Hub"
      pillBg="rgba(16, 185, 129, 0.2)"
      pillColor="#34d399"
      requiredRoles={['SUPPORT_QUALITY_AUDITOR', 'SUPPORT_AUDITOR', 'SUPPORT_ADMIN']}
    >
      <SupportKpiGrid
        items={[
          { id: 'runs', label: 'Audit Runs', value: vm.summary.totalRuns ?? vm.runs.length, subtitle: 'Executed compliance checks', valueColor: '#38bdf8' },
          { id: 'verified', label: 'Verified Seals', value: vm.summary.verifiedCount ?? vm.runs.filter((r) => r.verificationStatus === 'VERIFIED').length, subtitle: 'Cryptographically valid', valueColor: '#34d399' },
          { id: 'flagged', label: 'Flagged Findings', value: vm.summary.flaggedCount ?? 0, subtitle: 'Policy deviations', valueColor: '#ef4444' },
          { id: 'score', label: 'Compliance Score', value: `${vm.summary.complianceScore ?? 100}%`, subtitle: 'Quality SLA adherence', valueColor: '#fbbf24' },
        ]}
      />
      <section className="ticket-card" aria-label="Cryptographic Audit Runs">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>Cryptographic Evidence &amp; Audit Runs</h2>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void vm.refresh()}>Refresh</button>
        </div>
        <SupportStateView isLoading={vm.isLoading} error={vm.error} correlationId={vm.correlationId} isEmpty={!vm.isLoading && !vm.error && vm.runs.length === 0 && vm.tickets.length === 0} emptyMessage="No audit runs recorded." onRetry={() => void vm.refresh()} />
        {!vm.isLoading && !vm.error && vm.runs.length > 0 && (
          <div className="ticket-table-wrapper" style={{ marginBottom: 18 }}>
            <table className="ticket-table">
              <thead><tr><th>Run ID</th><th>Scope</th><th>Verification Status</th><th>Integrity Seal</th></tr></thead>
              <tbody>
                {vm.runs.map((r) => (
                  <tr key={String(r.id)}>
                    <td><span className="ref-code">{r.runCode || r.id}</span></td><td>{r.scope || 'FULL_SUPPORT'}</td>
                    <td><SupportStatusBadge value={r.verificationStatus || 'VERIFIED'} /></td><td style={{ fontFamily: 'monospace', fontSize: 11 }}>{r.integritySeal || 'SHA256-SEALED'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {!vm.isLoading && !vm.error && vm.tickets.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Ticket Ref</th><th>Subject</th><th>Status</th><th>Priority</th><th>Assignee</th></tr></thead>
              <tbody>
                {vm.tickets.map((t) => (
                  <tr key={String(t.id)}>
                    <td><span className="ref-code">{t.referenceCode || t.ticketNumber || t.id}</span></td>
                    <td>{t.subject}</td><td><SupportStatusBadge value={t.status} /></td><td><SupportStatusBadge value={t.priority || 'NORMAL'} /></td><td>{t.assigneeName || 'Unassigned'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </SupportShell>
  );
};
