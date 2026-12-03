import React from 'react';
import {
  Search,
  Filter,
  Clock,
  MessageSquare,
  FileText,
  User,
  Building2,
  ChevronRight,
} from 'lucide-react';
import {
  SupportTicket,
  TicketPriority,
  TicketStatus,
  SupportTier,
} from '../../types/system-admin-support.types';

export interface SupportTicketDeskTabProps {
  tickets: SupportTicket[];
  searchQuery: string;
  onSearchChange: (q: string) => void;
  priorityFilter: TicketPriority | 'ALL';
  onPriorityFilterChange: (p: TicketPriority | 'ALL') => void;
  statusFilter: TicketStatus | 'ALL';
  onStatusFilterChange: (s: TicketStatus | 'ALL') => void;
  tierFilter: SupportTier | 'ALL';
  onTierFilterChange: (t: SupportTier | 'ALL') => void;
  onSelectTicket: (t: SupportTicket) => void;
}

export const SupportTicketDeskTab: React.FC<SupportTicketDeskTabProps> = ({
  tickets,
  searchQuery,
  onSearchChange,
  priorityFilter,
  onPriorityFilterChange,
  statusFilter,
  onStatusFilterChange,
  tierFilter,
  onTierFilterChange,
  onSelectTicket,
}) => {
  return (
    <div className="space-y-4">
      {/* Search & Multi-Filter Controls */}
      <div className="bg-white p-4 rounded-2xl border border-slate-200 shadow-xs flex flex-col md:flex-row gap-3 items-stretch md:items-center justify-between">
        <div className="relative flex-1">
          <Search className="w-4 h-4 absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => onSearchChange(e.target.value)}
            placeholder="Search tickets by reference, customer, company, or subject keywords..."
            className="w-full pl-10 pr-4 py-2 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-900 placeholder:text-slate-400 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500 transition-all"
          />
        </div>

        <div className="flex items-center gap-2 overflow-x-auto pb-1 md:pb-0 [scrollbar-width:none]">
          <div className="flex items-center gap-1.5 shrink-0 text-xs font-semibold text-slate-500">
            <Filter className="w-3.5 h-3.5" />
            <span>Filters:</span>
          </div>

          <select
            value={priorityFilter}
            onChange={(e) => onPriorityFilterChange(e.target.value as any)}
            className="px-2.5 py-1.5 bg-slate-50 border border-slate-200 rounded-xl text-xs font-medium text-slate-700 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
          >
            <option value="ALL">All Priorities</option>
            <option value="P1_CRITICAL">P1 Critical</option>
            <option value="P2_HIGH">P2 High</option>
            <option value="P3_MEDIUM">P3 Medium</option>
            <option value="P4_LOW">P4 Low</option>
          </select>

          <select
            value={statusFilter}
            onChange={(e) => onStatusFilterChange(e.target.value as any)}
            className="px-2.5 py-1.5 bg-slate-50 border border-slate-200 rounded-xl text-xs font-medium text-slate-700 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
          >
            <option value="ALL">All Statuses</option>
            <option value="NEW">New</option>
            <option value="TRIAGED">Triaged</option>
            <option value="IN_PROGRESS">In Progress</option>
            <option value="WAITING_ON_CUSTOMER">Waiting on Customer</option>
            <option value="RESOLVED">Resolved</option>
            <option value="CLOSED">Closed</option>
          </select>

          <select
            value={tierFilter}
            onChange={(e) => onTierFilterChange(e.target.value as any)}
            className="px-2.5 py-1.5 bg-slate-50 border border-slate-200 rounded-xl text-xs font-medium text-slate-700 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
          >
            <option value="ALL">All Tiers</option>
            <option value="TIER_1_FRONTLINE">Tier 1 Frontline</option>
            <option value="TIER_2_TECHNICAL">Tier 2 Technical</option>
            <option value="TIER_3_ENGINEERING">Tier 3 Engineering</option>
            <option value="BILLING_SPECIALIST">Billing Specialist</option>
            <option value="SECURITY_INCIDENT">Security & Identity</option>
          </select>
        </div>
      </div>

      {/* Tickets Data Table */}
      <div className="bg-white rounded-2xl border border-slate-200 shadow-xs overflow-hidden">
        <div className="px-5 py-3.5 border-b border-slate-200 bg-slate-50/50 flex items-center justify-between text-xs text-slate-500">
          <span className="font-semibold text-slate-700">
            Showing {tickets.length} Enterprise Tickets
          </span>
          <span className="text-[11px] font-mono">
            Sorted by Last Activity (DESC)
          </span>
        </div>

        {tickets.length === 0 ? (
          <div className="py-16 text-center text-slate-400 text-xs">
            No tickets matching the specified filters or search query.
          </div>
        ) : (
          <div className="divide-y divide-slate-100">
            {tickets.map((t) => (
              <div
                key={t.id}
                onClick={() => onSelectTicket(t)}
                className="p-4 hover:bg-slate-50 transition-all flex flex-col md:flex-row md:items-center justify-between gap-4 cursor-pointer group"
              >
                <div className="space-y-1.5 min-w-0 flex-1">
                  <div className="flex items-center gap-2 flex-wrap">
                    <span
                      className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold ${
                        t.priority === 'P1_CRITICAL'
                          ? 'bg-rose-600 text-white'
                          : t.priority === 'P2_HIGH'
                          ? 'bg-amber-500 text-white'
                          : t.priority === 'P3_MEDIUM'
                          ? 'bg-blue-600 text-white'
                          : 'bg-slate-500 text-white'
                      }`}
                    >
                      {t.priority.replace('_', ' ')}
                    </span>

                    <span
                      className={`px-2 py-0.5 rounded-full text-[10px] font-semibold border ${
                        t.status === 'NEW'
                          ? 'bg-sky-50 text-sky-700 border-sky-200'
                          : t.status === 'IN_PROGRESS'
                          ? 'bg-blue-50 text-blue-700 border-blue-200'
                          : t.status === 'RESOLVED'
                          ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                          : t.status === 'WAITING_ON_CUSTOMER'
                          ? 'bg-amber-50 text-amber-700 border-amber-200'
                          : 'bg-slate-50 text-slate-700 border-slate-200'
                      }`}
                    >
                      {t.status.replace(/_/g, ' ')}
                    </span>

                    <span className="text-xs font-mono font-bold text-slate-900">
                      {t.referenceNumber}
                    </span>

                    <span className="text-slate-300">•</span>

                    <span className="inline-flex items-center gap-1 text-xs font-semibold text-slate-700">
                      <Building2 className="w-3 h-3 text-slate-400" />
                      {t.companyName}
                    </span>

                    <span className="text-slate-300">•</span>

                    <span className="text-[11px] text-slate-500 font-medium">
                      {t.customerName}
                    </span>
                  </div>

                  <h3 className="text-sm font-bold text-slate-900 group-hover:text-blue-600 transition-colors line-clamp-1">
                    {t.subject}
                  </h3>

                  <div className="flex items-center gap-4 text-xs text-slate-500 flex-wrap">
                    <span className="inline-flex items-center gap-1 font-medium">
                      <User className="w-3 h-3 text-slate-400" />
                      Assigned: <strong className="text-slate-700 font-semibold">{t.assignedAgent || 'Unassigned'}</strong> ({t.assignedTeam})
                    </span>

                    <span className="inline-flex items-center gap-1 text-[11px] font-mono text-slate-400">
                      Channel: {t.channel}
                    </span>

                    <div className="flex items-center gap-1.5">
                      {t.tags.slice(0, 3).map((tag, i) => (
                        <span key={i} className="px-1.5 py-0.2 rounded bg-slate-100 text-[10px] font-mono text-slate-600">
                          #{tag}
                        </span>
                      ))}
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-4 shrink-0 md:pl-4 justify-between md:justify-end border-t md:border-t-0 pt-2 md:pt-0 border-slate-100">
                  <div className="text-right">
                    <div className="inline-flex items-center gap-1 text-[11px] font-mono font-bold text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded-full border border-emerald-200">
                      <Clock className="w-3 h-3 text-emerald-600" />
                      <span>SLA: Met</span>
                    </div>
                    <div className="flex items-center justify-end gap-2 text-[11px] text-slate-400 mt-1">
                      <span className="inline-flex items-center gap-0.5">
                        <MessageSquare className="w-3 h-3" />
                        {t.messagesCount}
                      </span>
                      <span className="inline-flex items-center gap-0.5">
                        <FileText className="w-3 h-3" />
                        {t.internalNotesCount}
                      </span>
                    </div>
                  </div>

                  <ChevronRight className="w-4 h-4 text-slate-400 group-hover:text-blue-600 group-hover:translate-x-0.5 transition-all" />
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
