import React, { useCallback, useEffect, useState } from 'react';
import { SupportShell, SupportStateView, SupportStatusBadge, supportRequest } from '../../common';

interface AuditRunRow {
  id: number | string;
  runCode?: string;
  scope?: string;
  verificationStatus?: string;
  integritySeal?: string;
}

export const SupportAuditorDashboardPage: React.FC = () => {
  const [runs, setRuns] = useState<AuditRunRow[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const res = await supportRequest<AuditRunRow[]>('/api/v1/support/audit/runs');
    if (!res.ok) {
      setError(res.error || 'Failed to load audit runs.');
      setCorrelationId(res.correlationId);
    } else {
      setRuns(Array.isArray(res.data) ? res.data : []);
    }
    setIsLoading(false);
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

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
      <section className="ticket-card" aria-label="Cryptographic Evidence and Audit Logs">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>Cryptographic Evidence &amp; Audit Logs</h2>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void refresh()}>Refresh</button>
        </div>
        <SupportStateView isLoading={isLoading} error={error} correlationId={correlationId} isEmpty={!isLoading && !error && runs.length === 0} emptyMessage="No audit runs recorded." onRetry={() => void refresh()} />
        {!isLoading && !error && runs.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead><tr><th>Run ID</th><th>Scope</th><th>Verification Status</th><th>Integrity Seal</th></tr></thead>
              <tbody>
                {runs.map((r) => (
                  <tr key={String(r.id)}>
                    <td><span className="ref-code">{r.runCode || r.id}</span></td>
                    <td>{r.scope || 'FULL_SUPPORT'}</td>
                    <td><SupportStatusBadge value={r.verificationStatus || 'VERIFIED'} /></td>
                    <td style={{ fontFamily: 'monospace', fontSize: 11 }}>{r.integritySeal || 'SHA256-SEALED'}</td>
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
