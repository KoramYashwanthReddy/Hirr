import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { SupportKpiGrid, SupportShell, SupportStateView, SupportStatusBadge } from '../../common';
import { SupportKpiItem } from '../../common/types/support-common.types';
import { fetchSupportModuleData } from '../api/support-module.api';
import { SupportModuleConfig, SupportModuleRow } from '../types/support-module.types';

interface ConsoleProps {
  config: SupportModuleConfig;
}

const PRIORITY_KEYS = ['referenceCode', 'reference', 'code', 'id', 'title', 'name', 'subject', 'status', 'severity', 'priority', 'category', 'createdAt'];

function pickColumns(rows: SupportModuleRow[]): string[] {
  if (rows.length === 0) return [];
  const allKeys = Object.keys(rows[0]).filter((k) => {
    const val = rows[0][k];
    return val === null || typeof val !== 'object';
  });
  const ordered = PRIORITY_KEYS.filter((k) => allKeys.includes(k));
  for (const k of allKeys) {
    if (!ordered.includes(k) && ordered.length < 6) ordered.push(k);
  }
  return ordered.slice(0, 6);
}

export const SupportModuleConsole: React.FC<ConsoleProps> = ({ config }) => {
  const [rows, setRows] = useState<SupportModuleRow[]>([]);
  const [kpis, setKpis] = useState<SupportKpiItem[]>([]);
  const [search, setSearch] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [correlationId, setCorrelationId] = useState<string | null>(null);
  const [selected, setSelected] = useState<SupportModuleRow | null>(null);

  const load = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    const res = await fetchSupportModuleData(config);
    setRows(res.rows);
    setKpis(res.kpis);
    setError(res.error);
    setCorrelationId(res.correlationId);
    setIsLoading(false);
  }, [config]);

  useEffect(() => {
    void load();
  }, [load]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return rows;
    return rows.filter((r) => JSON.stringify(r).toLowerCase().includes(q));
  }, [rows, search]);

  const columns = useMemo(() => pickColumns(filtered), [filtered]);

  return (
    <SupportShell
      activeNav={config.activeNav}
      roleCode={config.requiredRoles[0] || 'SUPPORT_ADMIN'}
      badgeText={config.badgeText}
      badgeBg={`linear-gradient(135deg, ${config.accentColor}, #0f172a)`}
      title={config.title}
      subtitle={config.subtitle}
      subtitleColor={config.accentColor}
      pillText={config.pillText}
      requiredRoles={config.requiredRoles}
    >
      <SupportKpiGrid items={kpis} />
      <section className="ticket-card" aria-label={config.title}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14, flexWrap: 'wrap', gap: 10 }}>
          <h2 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>{config.title}</h2>
          <div style={{ display: 'flex', gap: 8 }}>
            <input type="text" className="ticket-input" placeholder="Filter records..." value={search} onChange={(e) => setSearch(e.target.value)} />
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => void load()}>Refresh</button>
          </div>
        </div>
        <SupportStateView isLoading={isLoading} error={error} correlationId={correlationId} isEmpty={!isLoading && !error && filtered.length === 0} emptyMessage="No records returned by backend endpoint." onRetry={() => void load()} />
        {!isLoading && !error && filtered.length > 0 && (
          <div className="ticket-table-wrapper">
            <table className="ticket-table">
              <thead>
                <tr>
                  {columns.map((c) => <th key={c}>{c.replace(/([A-Z])/g, ' $1').toUpperCase()}</th>)}
                  <th>Inspect</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((row, idx) => (
                  <tr key={String(row.id ?? idx)}>
                    {columns.map((col) => {
                      const val = row[col];
                      if (col === 'status' || col === 'severity' || col === 'priority') {
                        return <td key={col}><SupportStatusBadge value={String(val || 'ACTIVE')} /></td>;
                      }
                      if (col === 'id' || col === 'referenceCode' || col === 'reference' || col === 'code') {
                        return <td key={col}><span className="ref-code">{String(val ?? '-')}</span></td>;
                      }
                      return <td key={col}>{val !== null && val !== undefined ? String(val) : '-'}</td>;
                    })}
                    <td>
                      <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => setSelected(row)}>Details</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
      {selected && (
        <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Record Details">
          <div className="ticket-drawer">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', borderBottom: '1px solid #334155', paddingBottom: 10, marginBottom: 14 }}>
              <h3 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>{config.title} &mdash; Record Details</h3>
              <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => setSelected(null)}>&times;</button>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              {Object.entries(selected).map(([k, v]) => (
                <div key={k} style={{ padding: 10, background: '#1e293b', borderRadius: 6, fontSize: 12 }}>
                  <div style={{ color: '#94a3b8', fontWeight: 600, marginBottom: 2 }}>{k}</div>
                  <div style={{ color: '#f8fafc', wordBreak: 'break-word' }}>{typeof v === 'object' && v !== null ? JSON.stringify(v) : String(v ?? '-')}</div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </SupportShell>
  );
};
