import React, { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { INCIDENTS_MODULES } from '../data/support-modules-incidents.data';
import { AI_MODULES } from '../data/support-modules-ai.data';
import { ANALYTICS_MODULES } from '../data/support-modules-analytics.data';
import { SECURITY_MODULES } from '../data/support-modules-security.data';
import { INFRA_MODULES } from '../data/support-modules-infra.data';
import { SupportModuleConfig } from '../types/support-module.types';

const MODULE_GROUPS: Array<{ id: string; label: string; items: SupportModuleConfig[] }> = [
  { id: 'incidents', label: 'Incidents, Escalations & Continuity', items: INCIDENTS_MODULES },
  { id: 'ai', label: 'AI Copilot, Knowledge & Automation', items: AI_MODULES },
  { id: 'analytics', label: 'Analytics, Forecasting & CX', items: ANALYTICS_MODULES },
  { id: 'security', label: 'Security, Privacy & Trust', items: SECURITY_MODULES },
  { id: 'infra', label: 'Platform Operations & Governance', items: INFRA_MODULES },
];

export const SupportModulesDirectorySection: React.FC = () => {
  const [query, setQuery] = useState('');
  const [selectedGroup, setSelectedGroup] = useState('all');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return MODULE_GROUPS
      .filter((g) => selectedGroup === 'all' || g.id === selectedGroup)
      .map((g) => ({
        ...g,
        items: g.items.filter(
          (m) =>
            !q ||
            m.title.toLowerCase().includes(q) ||
            m.subtitle.toLowerCase().includes(q) ||
            m.slug.toLowerCase().includes(q),
        ),
      }))
      .filter((g) => g.items.length > 0);
  }, [query, selectedGroup]);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
      <div className="support-panel" style={{ padding: 16, display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'center' }}>
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Search 59 support modules by name, domain, or endpoint..."
          className="support-input"
          style={{ flex: '1 1 280px' }}
          aria-label="Search support modules"
        />
        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <button
            type="button"
            className={`support-btn ${selectedGroup === 'all' ? 'support-btn-primary' : 'support-btn-secondary'}`}
            onClick={() => setSelectedGroup('all')}
          >
            All Domains
          </button>
          {MODULE_GROUPS.map((g) => (
            <button
              key={g.id}
              type="button"
              className={`support-btn ${selectedGroup === g.id ? 'support-btn-primary' : 'support-btn-secondary'}`}
              onClick={() => setSelectedGroup(g.id)}
            >
              {g.label} ({g.items.length})
            </button>
          ))}
        </div>
      </div>

      {filtered.length === 0 ? (
        <div className="support-panel support-empty">No support modules matched your filter.</div>
      ) : (
        filtered.map((group) => (
          <section key={group.id} className="support-panel" style={{ padding: 18 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
              <h2 style={{ fontSize: 15, fontWeight: 700, margin: 0 }}>{group.label}</h2>
              <span style={{ fontSize: 12, color: '#94a3b8' }}>{group.items.length} modules</span>
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(260px, 1fr))', gap: 12 }}>
              {group.items.map((mod) => (
                <Link
                  key={mod.slug}
                  to={`/${mod.slug}`}
                  className="support-panel"
                  style={{
                    padding: 14,
                    textDecoration: 'none',
                    color: 'inherit',
                    display: 'flex',
                    flexDirection: 'column',
                    gap: 6,
                    borderColor: 'rgba(148,163,184,0.22)',
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
                    <span style={{ fontSize: 13, fontWeight: 700 }}>{mod.title}</span>
                    <span className="support-badge" style={{ background: 'rgba(56,189,248,0.16)', color: '#38bdf8' }}>
                      {mod.badgeText}
                    </span>
                  </div>
                  <span style={{ fontSize: 12, color: '#94a3b8' }}>{mod.subtitle}</span>
                  <span style={{ fontSize: 11, fontFamily: 'monospace', color: '#64748b' }}>{mod.listEndpoint}</span>
                </Link>
              ))}
            </div>
          </section>
        ))
      )}
    </div>
  );
};
