import React from 'react';
import {
  LifeBuoy,
  Plus,
  Flame,
  RefreshCw,
  Clock,
} from 'lucide-react';
import { SupportTabId } from '../../types/system-admin-support.types';

export interface SupportHeaderProps {
  activeTab?: SupportTabId;
  isLoading?: boolean;
  onRefresh: () => void;
  onOpenNewTicket: () => void;
  onOpenDeclareIncident: () => void;
}

const TAB_TITLES: Record<SupportTabId, { title: string; subtitle: string }> = {
  'command-center': {
    title: 'Support Command Center',
    subtitle: 'Global SLA Monitoring, Omnichannel Telemetry, and Executive Operations',
  },
  'tickets': {
    title: 'Enterprise Ticket Desk',
    subtitle: 'Omnichannel Queue, Multi-Tier SLA Tracking, and Live Customer Inquiries',
  },
  'triage': {
    title: 'Triage & Routing Engine',
    subtitle: 'Automated Intent Classification, Queue Distribution, and Skill Balancing',
  },
  'escalations': {
    title: 'Escalations & Major Incidents',
    subtitle: 'P1/P2 Incident War Room Activation, Commander Coordination, and RCA',
  },
  'sla': {
    title: 'Enterprise SLA Matrix',
    subtitle: 'Tiered Target Clocks, Business Hours Calendars, and Breach Prevention',
  },
  'teams': {
    title: 'Workforce & Teams Roster',
    subtitle: 'Global Tier 1 to Tier 3 Engineers, Shift Allocation, and Active Workloads',
  },
  'knowledge': {
    title: 'Knowledge Base & Macros',
    subtitle: 'Canned Responses, Standard Operating Procedures, and Rapid Solution Snippets',
  },
  'copilot': {
    title: 'Omnichannel AI Copilot',
    subtitle: 'Sentiment Detection, Smart Response Drafting, and Automated Assistance',
  },
  'audit': {
    title: 'Support Audit & Compliance',
    subtitle: 'Cryptographic SHA-256 Ledger, PII Redaction, and Access Governance',
  },
};

export const SupportHeader: React.FC<SupportHeaderProps> = ({
  activeTab = 'command-center',
  isLoading = false,
  onRefresh,
  onOpenNewTicket,
  onOpenDeclareIncident,
}) => {
  const meta = TAB_TITLES[activeTab] || TAB_TITLES['command-center'];

  return (
    <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 pb-6 border-b border-slate-200 mb-6">
      <div className="flex items-center gap-3.5">
        <div className="w-11 h-11 rounded-2xl bg-blue-600 flex items-center justify-center text-white shadow-md shadow-blue-500/20 shrink-0">
          <LifeBuoy className="w-6 h-6" />
        </div>
        <div>
          <div className="flex items-center gap-2.5">
            <h1 className="text-xl font-bold font-display text-slate-900 tracking-tight">
              {meta.title}
            </h1>
            <span className="px-2 py-0.5 rounded-full text-[10px] font-mono font-bold bg-emerald-50 text-emerald-700 border border-emerald-200 uppercase tracking-wide flex items-center gap-1">
              <span className="w-1.5 h-1.5 rounded-full bg-emerald-500 animate-pulse" />
              MNC Tier 24/7 Live
            </span>
          </div>
          <p className="text-xs text-slate-500 mt-0.5 flex items-center gap-2">
            <span>{meta.subtitle}</span>
            <span className="inline-flex items-center gap-1 font-mono text-[11px] text-slate-400 bg-slate-100 px-1.5 py-0.5 rounded">
              <Clock className="w-3 h-3 text-slate-400" />
              UTC {new Date().toISOString().substring(11, 16)}
            </span>
          </p>
        </div>
      </div>

      <div className="flex items-center gap-2.5 flex-wrap">
        <button
          type="button"
          onClick={onRefresh}
          disabled={isLoading}
          className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-600 hover:text-slate-900 hover:bg-slate-50 transition-colors cursor-pointer"
          title="Refresh Support Telemetry"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin text-blue-600' : ''}`} />
          <span>Sync</span>
        </button>

        {activeTab === 'escalations' ? (
          <button
            type="button"
            onClick={onOpenDeclareIncident}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold transition-all shadow-sm shadow-rose-600/20 cursor-pointer"
          >
            <Flame className="w-4 h-4" />
            <span>Declare P1 Incident</span>
          </button>
        ) : (
          <button
            type="button"
            onClick={onOpenNewTicket}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 text-white hover:bg-blue-700 text-xs font-bold transition-all shadow-sm shadow-blue-600/20 cursor-pointer"
          >
            <Plus className="w-4 h-4" />
            <span>New Enterprise Ticket</span>
          </button>
        )}
      </div>
    </div>
  );
};
