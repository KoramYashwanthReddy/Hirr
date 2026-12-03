import React from 'react';
import { Building2, Mail, User } from 'lucide-react';
import { SupportAgent, SupportTicket, TicketStatus } from '../../types/system-admin-support.types';

export const SupportTicketMetadataPanel: React.FC<{
  ticket: SupportTicket;
  agents: SupportAgent[];
  onUpdateStatus: (id: string, status: TicketStatus) => void;
  onAssignTicket: (id: string, agentName: string, team: string) => void;
}> = ({ ticket, agents, onUpdateStatus, onAssignTicket }) => (

  <div className="p-6 bg-slate-50/50 space-y-5">
    {/* Customer & Company 360 */}
    <div>
      <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider mb-2">
        Customer Context
      </div>
      <div className="p-3 bg-white rounded-2xl border border-slate-200 space-y-2 text-xs">
        <div className="flex items-center gap-2">
          <Building2 className="w-4 h-4 text-slate-400" />
          <strong className="text-slate-800">{ticket.companyName}</strong>
        </div>
        <div className="flex items-center gap-2">
          <User className="w-4 h-4 text-slate-400" />
          <span className="text-slate-600">{ticket.customerName}</span>
        </div>
        <div className="flex items-center gap-2">
          <Mail className="w-4 h-4 text-slate-400" />
          <span className="text-slate-600 font-mono text-[11px]">{ticket.customerEmail}</span>
        </div>
      </div>
    </div>

    {/* Status & Assignment Controls */}
    <div className="space-y-3">
      <div>
        <label className="block text-[11px] font-bold text-slate-400 uppercase tracking-wider mb-1">
          Ticket Status
        </label>
        <select
          value={ticket.status}
          onChange={(e) => onUpdateStatus(ticket.id, e.target.value as any)}
          className="w-full p-2 bg-white border border-slate-200 rounded-xl text-xs font-semibold text-slate-800 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
        >
          <option value="NEW">New</option>
          <option value="TRIAGED">Triaged</option>
          <option value="IN_PROGRESS">In Progress</option>
          <option value="WAITING_ON_CUSTOMER">Waiting on Customer</option>
          <option value="RESOLVED">Resolved</option>
          <option value="CLOSED">Closed</option>
        </select>
      </div>

      <div>
        <label className="block text-[11px] font-bold text-slate-400 uppercase tracking-wider mb-1">
          Assigned Agent
        </label>
        <select
          value={ticket.assignedAgent || ''}
          onChange={(e) => {
            const agent = agents.find((a) => a.fullName === e.target.value);
            if (agent) onAssignTicket(ticket.id, agent.fullName, agent.team);
          }}
          className="w-full p-2 bg-white border border-slate-200 rounded-xl text-xs font-semibold text-slate-800 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
        >
          <option value="">Unassigned Queue</option>
          {agents.map((a) => (
            <option key={a.id} value={a.fullName}>
              {a.fullName} ({a.tier.replace(/_/g, ' ')})
            </option>
          ))}
        </select>
      </div>
    </div>

    {/* SLA Clocks */}
    <div>
      <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider mb-2">
        SLA Compliance Clock
      </div>
      <div className="p-3 bg-white rounded-2xl border border-slate-200 space-y-2 text-xs">
        <div className="flex items-center justify-between">
          <span className="text-slate-500">First Response:</span>
          <span className="font-mono font-bold text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded">
            Met in 14m
          </span>
        </div>
        <div className="flex items-center justify-between">
          <span className="text-slate-500">Resolution Deadline:</span>
          <span className="font-mono font-bold text-slate-800">
            {new Date(ticket.resolutionDue).toLocaleTimeString()}
          </span>
        </div>
      </div>
    </div>
  </div>
);

