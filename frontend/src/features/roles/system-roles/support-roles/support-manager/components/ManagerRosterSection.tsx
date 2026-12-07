import React from 'react';
import { SupportStatusBadge } from '../../common';
import { ManagerAgentItem } from '../types/support-manager.types';

interface RosterSectionProps {
  agents: ManagerAgentItem[];
  onRefresh: () => void;
  onToggleStatus: (agentId: string | number, nextStatus: string) => void;
  onSelectCapacity: (agent: ManagerAgentItem) => void;
}

export const ManagerRosterSection: React.FC<RosterSectionProps> = ({
  agents,
  onRefresh,
  onToggleStatus,
  onSelectCapacity,
}) => (
  <section className="ticket-card" aria-label="Live Agent Workload Roster">
    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
      <div>
        <h2 style={{ margin: '0 0 2px 0', fontSize: 16, color: '#f8fafc' }}>Live Agent Workload &amp; Capacity Roster</h2>
        <p style={{ color: '#94a3b8', fontSize: 12, margin: 0 }}>Supervise availability states and adjust agent intake limits.</p>
      </div>
      <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onRefresh}>Refresh Workloads</button>
    </div>
    <div className="ticket-table-wrapper">
      <table className="ticket-table">
        <thead><tr><th>Agent ID</th><th>Agent Name</th><th>Availability Status</th><th>Active / Capacity</th><th>Supervisor Controls</th></tr></thead>
        <tbody>
          {agents.length === 0 ? (
            <tr><td colSpan={5} className="ticket-empty">No agent workloads returned.</td></tr>
          ) : (
            agents.map((a) => {
              const st = (a.availabilityStatus || a.status || 'OFFLINE').toUpperCase();
              return (
                <tr key={String(a.agentId)}>
                  <td><span className="ref-code">#{a.agentId}</span></td>
                  <td>{a.agentName || a.name || `Agent #${a.agentId}`}</td>
                  <td><SupportStatusBadge value={st} /></td>
                  <td>{a.activeTicketCount ?? a.activeTickets ?? 0} / {a.maxCapacity ?? 5}</td>
                  <td style={{ display: 'flex', gap: 6 }}>
                    <button type="button" className="ticket-btn ticket-btn-secondary" onClick={() => onToggleStatus(a.agentId, st === 'AVAILABLE' ? 'BUSY' : 'AVAILABLE')}>Toggle Status</button>
                    <button type="button" className="ticket-btn ticket-btn-primary" onClick={() => onSelectCapacity(a)}>Capacity</button>
                  </td>
                </tr>
              );
            })
          )}
        </tbody>
      </table>
    </div>
  </section>
);
