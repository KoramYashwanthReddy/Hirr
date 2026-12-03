import React from 'react';
import {
  Flame,
  Clock,
  ArrowRight,
  Video,
  Bot,
  ExternalLink,
} from 'lucide-react';
import {
  SupportTicket,
  MajorIncident,
  SupportAgent,
} from '../../types/system-admin-support.types';

export interface SupportCommandCenterTabProps {
  tickets: SupportTicket[];
  incidents: MajorIncident[];
  agents: SupportAgent[];
  onSelectTicket: (ticket: SupportTicket) => void;
  onNavigateTab: (tabId: any) => void;
}

export const SupportCommandCenterTab: React.FC<SupportCommandCenterTabProps> = ({
  tickets,
  incidents,
  agents,
  onSelectTicket,
  onNavigateTab,
}) => {
  const activeIncident = incidents.find((i) => i.status !== 'RESOLVED' && i.status !== 'POST_MORTEM');
  const criticalTickets = tickets.filter(
    (t) => (t.priority === 'P1_CRITICAL' || t.priority === 'P2_HIGH') && t.status !== 'RESOLVED' && t.status !== 'CLOSED'
  );

  return (
    <div className="space-y-6">
      {/* Active Major Incident Alert Banner */}
      {activeIncident && (
        <div className="p-4 bg-gradient-to-r from-rose-500/10 via-amber-500/5 to-transparent rounded-2xl border-2 border-rose-300/80 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4 animate-in fade-in">
          <div className="flex items-start gap-3.5">
            <div className="w-10 h-10 rounded-xl bg-rose-600 text-white flex items-center justify-center shrink-0 shadow-md shadow-rose-600/20">
              <Flame className="w-5 h-5 animate-pulse" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-rose-600 text-white uppercase tracking-wider">
                  {activeIncident.severity} MAJOR INCIDENT
                </span>
                <span className="text-xs font-mono font-bold text-slate-800">
                  {activeIncident.incidentNumber}
                </span>
                <span className="text-[11px] font-semibold text-rose-700 bg-rose-100 px-2 py-0.5 rounded-full">
                  Status: {activeIncident.status}
                </span>
              </div>
              <h3 className="text-sm font-bold text-slate-900 mt-1">
                {activeIncident.title}
              </h3>
              <p className="text-xs text-slate-600 mt-0.5">
                Commander: <span className="font-semibold text-slate-800">{activeIncident.commanderName}</span> • Impacted: <span className="font-semibold text-rose-700">{activeIncident.impactedEnterpriseTenants} Enterprise Tenants</span> • Services: {activeIncident.affectedServices.join(', ')}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2.5 shrink-0">
            <a
              href={activeIncident.warRoomBridgeUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold transition-all shadow-xs"
            >
              <Video className="w-4 h-4" />
              <span>Join War Room</span>
              <ExternalLink className="w-3 h-3 ml-0.5 opacity-80" />
            </a>
          </div>
        </div>
      )}

      {/* Grid: High Urgency Queue + Live Agent Roster */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* High Urgency Ticket Stream */}
        <div className="lg:col-span-2 bg-white rounded-2xl border border-slate-200 p-5 shadow-xs">
          <div className="flex items-center justify-between pb-3.5 border-b border-slate-100 mb-3.5">
            <div className="flex items-center gap-2">
              <span className="w-2.5 h-2.5 rounded-full bg-rose-500 animate-ping" />
              <h2 className="text-sm font-bold text-slate-900">
                P1 / P2 Critical Escalation Queue
              </h2>
            </div>
            <button
              type="button"
              onClick={() => onNavigateTab('tickets')}
              className="text-xs font-semibold text-blue-600 hover:text-blue-700 flex items-center gap-1"
            >
              <span>View All Tickets ({tickets.length})</span>
              <ArrowRight className="w-3.5 h-3.5" />
            </button>
          </div>

          {criticalTickets.length === 0 ? (
            <div className="py-12 text-center text-slate-400 text-xs">
              No active P1 or P2 critical tickets in queue. All SLAs green.
            </div>
          ) : (
            <div className="divide-y divide-slate-100">
              {criticalTickets.map((ticket) => (
                <div
                  key={ticket.id}
                  onClick={() => onSelectTicket(ticket)}
                  className="py-3.5 flex items-start justify-between gap-4 hover:bg-slate-50/80 -mx-2 px-2 rounded-xl transition-all cursor-pointer group"
                >
                  <div className="space-y-1 min-w-0">
                    <div className="flex items-center gap-2 flex-wrap">
                      <span
                        className={`px-1.5 py-0.5 rounded text-[10px] font-mono font-bold ${
                          ticket.priority === 'P1_CRITICAL'
                            ? 'bg-rose-600 text-white'
                            : 'bg-amber-500 text-white'
                        }`}
                      >
                        {ticket.priority.replace('_', ' ')}
                      </span>
                      <span className="text-xs font-mono font-bold text-slate-600">
                        {ticket.referenceNumber}
                      </span>
                      <span className="text-[11px] font-semibold text-slate-400">•</span>
                      <span className="text-xs font-semibold text-slate-800">
                        {ticket.companyName}
                      </span>
                      <span className="text-[10px] px-1.5 py-0.2 rounded bg-slate-100 font-mono text-slate-600">
                        {ticket.channel}
                      </span>
                    </div>

                    <h4 className="text-xs font-semibold text-slate-900 group-hover:text-blue-600 transition-colors line-clamp-1">
                      {ticket.subject}
                    </h4>

                    <div className="flex items-center gap-3 text-[11px] text-slate-500">
                      <span>Assigned: <strong className="text-slate-700">{ticket.assignedAgent || 'Unassigned Queue'}</strong></span>
                      <span>Team: <strong className="text-slate-700">{ticket.assignedTeam}</strong></span>
                    </div>
                  </div>

                  <div className="text-right shrink-0">
                    <div className="inline-flex items-center gap-1 text-[11px] font-mono font-bold text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded-full border border-emerald-200">
                      <Clock className="w-3 h-3 text-emerald-600" />
                      <span>SLA: Green</span>
                    </div>
                    <div className="text-[10px] text-slate-400 mt-1">
                      {ticket.messagesCount} msgs • {ticket.internalNotesCount} notes
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Live Support Staffing & Capacity */}
        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between pb-3.5 border-b border-slate-100 mb-3.5">
              <h2 className="text-sm font-bold text-slate-900">
                Live Support Workforce
              </h2>
              <button
                type="button"
                onClick={() => onNavigateTab('teams')}
                className="text-xs font-semibold text-blue-600 hover:text-blue-700"
              >
                Team Matrix
              </button>
            </div>

            <div className="space-y-3">
              {agents.map((agent) => (
                <div key={agent.id} className="p-2.5 rounded-xl border border-slate-100 hover:border-slate-200 transition-all flex items-center justify-between">
                  <div className="flex items-center gap-2.5 min-w-0">
                    <div className="relative">
                      <div className="w-8 h-8 rounded-full bg-slate-200 font-bold text-xs text-slate-700 flex items-center justify-center">
                        {agent.fullName.split(' ').map((n) => n[0]).join('')}
                      </div>
                      <span
                        className={`absolute -bottom-0.5 -right-0.5 w-2.5 h-2.5 rounded-full border-2 border-white ${
                          agent.status === 'ONLINE'
                            ? 'bg-emerald-500'
                            : agent.status === 'BUSY'
                            ? 'bg-rose-500'
                            : 'bg-slate-400'
                        }`}
                      />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs font-bold text-slate-800 truncate">
                        {agent.fullName}
                      </div>
                      <div className="text-[10px] text-slate-400 truncate">
                        {agent.team}
                      </div>
                    </div>
                  </div>

                  <div className="text-right shrink-0">
                    <div className="text-xs font-mono font-bold text-slate-700">
                      {agent.activeTicketsCount} / {agent.maxCapacity} load
                    </div>
                    <div className="text-[10px] font-semibold text-emerald-600">
                      ★ {agent.csatScore} CSAT
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="mt-4 pt-4 border-t border-slate-100 bg-slate-50 -mx-5 -mb-5 p-4 rounded-b-2xl flex items-center justify-between">
            <div className="flex items-center gap-2 text-xs text-slate-600">
              <Bot className="w-4 h-4 text-blue-600" />
              <span>AI Auto-Triage Engine: Active</span>
            </div>
            <button
              type="button"
              onClick={() => onNavigateTab('copilot')}
              className="text-xs font-bold text-blue-600 hover:text-blue-700"
            >
              Configure AI
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
