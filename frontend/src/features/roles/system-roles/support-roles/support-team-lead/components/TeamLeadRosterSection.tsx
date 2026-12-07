import React from 'react';
import { SupportStatusBadge } from '../../common';
import { TeamAgentAvailability } from '../types/support-team-lead.types';

interface RosterProps {
  roster: TeamAgentAvailability[];
}

export const TeamLeadRosterSection: React.FC<RosterProps> = ({ roster }) => (
  <section className="ticket-card" aria-label="Team Workload and Agent Availability">
    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
      <h2 style={{ margin: 0, fontSize: 15, color: '#f8fafc' }}>Team Workload &amp; Agent Availability</h2>
      <span style={{ fontSize: 12, color: '#94a3b8' }}>Real-time Staff Capacity Monitor</span>
    </div>
    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))', gap: 12 }}>
      {roster.length === 0 ? (
        <span style={{ color: '#64748b', fontSize: 12 }}>No roster agents returned.</span>
      ) : (
        roster.map((a) => (
          <div key={String(a.agentId)} style={{ background: '#0f172a', padding: 12, borderRadius: 8, border: '1px solid #334155' }}>
            <div style={{ fontWeight: 600, fontSize: 13, color: '#f8fafc' }}>{a.agentName || a.name || `Agent #${a.agentId}`}</div>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 6 }}>
              <SupportStatusBadge value={a.status} />
              <span style={{ fontSize: 11, color: '#94a3b8' }}>{a.activeTickets ?? 0} / {a.maxCapacity ?? 5}</span>
            </div>
          </div>
        ))
      )}
    </div>
  </section>
);
