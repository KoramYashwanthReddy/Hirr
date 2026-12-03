import React from 'react';
import {
  Users,
  Mail,
  UserCheck,
  Star,
  CheckCircle,
} from 'lucide-react';
import { SupportAgent } from '../../types/system-admin-support.types';

export interface SupportTeamsTabProps {
  agents: SupportAgent[];
  onToggleStatus: (id: string, status: SupportAgent['status']) => void;
}

export const SupportTeamsTab: React.FC<SupportTeamsTabProps> = ({
  agents,
  onToggleStatus,
}) => {
  return (
    <div className="space-y-6">
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h2 className="text-sm font-bold text-slate-900 flex items-center gap-2">
            <Users className="w-4 h-4 text-blue-600" />
            <span>Support Engineering Workforce & Roster</span>
          </h2>
          <p className="text-xs text-slate-500 mt-1">
            Global coverage distributed across Tier 1 Frontline, Tier 2 Technical Specialists, Tier 3 Infrastructure Engineers, Billing and Identity Security teams.
          </p>
        </div>
      </div>

      {agents.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-12 text-center shadow-xs">
          <div className="w-12 h-12 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center mx-auto mb-3">
            <Users className="w-6 h-6" />
          </div>
          <h3 className="text-sm font-bold text-slate-900">No Support Agents Assigned</h3>
          <p className="text-xs text-slate-500 mt-1 max-w-md mx-auto">
            Team memberships and support engineer rosters configured in the backend support module will appear dynamically here.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
          {agents.map((agent) => (
            <div
              key={agent.id}
              className="bg-white rounded-2xl border border-slate-200 p-5 shadow-xs space-y-4 hover:border-slate-300 transition-all flex flex-col justify-between"
            >
              <div>
                <div className="flex items-start justify-between gap-3 mb-3">
                  <div className="flex items-center gap-3">
                    <div className="relative">
                      <div className="w-11 h-11 rounded-2xl bg-slate-100 font-bold text-sm text-slate-700 flex items-center justify-center border border-slate-200">
                        {agent.fullName.split(' ').map((n) => n[0]).join('')}
                      </div>
                      <span
                        className={`absolute -bottom-0.5 -right-0.5 w-3 h-3 rounded-full border-2 border-white ${
                          agent.status === 'ONLINE'
                            ? 'bg-emerald-500'
                            : agent.status === 'BUSY'
                            ? 'bg-rose-500'
                            : 'bg-slate-400'
                        }`}
                      />
                    </div>
                    <div>
                      <h3 className="text-sm font-bold text-slate-900">
                        {agent.fullName}
                      </h3>
                      <div className="text-[11px] text-slate-500">{agent.role}</div>
                    </div>
                  </div>

                  <select
                    value={agent.status}
                    onChange={(e) => onToggleStatus(agent.id, e.target.value as any)}
                    className="px-2 py-1 bg-slate-50 border border-slate-200 rounded-lg text-[10px] font-mono font-bold text-slate-700"
                  >
                    <option value="ONLINE">ONLINE</option>
                    <option value="BUSY">BUSY</option>
                    <option value="AWAY">AWAY</option>
                    <option value="OFFLINE">OFFLINE</option>
                  </select>
                </div>

                <div className="space-y-2 text-xs">
                  <div className="flex items-center justify-between text-slate-600">
                    <span>Team:</span>
                    <strong className="text-slate-800">{agent.team}</strong>
                  </div>

                  <div className="flex items-center justify-between text-slate-600">
                    <span>Tier:</span>
                    <span className="px-1.5 py-0.5 rounded bg-blue-50 text-blue-700 font-mono text-[10px] font-bold">
                      {agent.tier.replace(/_/g, ' ')}
                    </span>
                  </div>

                  <div className="space-y-1 pt-1">
                    <div className="flex items-center justify-between text-[11px] text-slate-500">
                      <span>Workload Capacity:</span>
                      <span className="font-mono font-bold text-slate-700">
                        {agent.activeTicketsCount} / {agent.maxCapacity} Tickets
                      </span>
                    </div>
                    <div className="w-full bg-slate-100 rounded-full h-1.5 overflow-hidden">
                      <div
                        className={`h-full rounded-full ${
                          agent.activeTicketsCount / agent.maxCapacity > 0.8
                            ? 'bg-rose-500'
                            : 'bg-blue-600'
                        }`}
                        style={{ width: `${(agent.activeTicketsCount / agent.maxCapacity) * 100}%` }}
                      />
                    </div>
                  </div>
                </div>
              </div>

              <div className="pt-3 border-t border-slate-100 flex items-center justify-between text-xs">
                <span className="text-slate-400 font-mono text-[11px]">
                  {agent.resolvedTodayCount} resolved today
                </span>
                <span className="inline-flex items-center gap-1 font-semibold text-emerald-600">
                  <Star className="w-3.5 h-3.5 fill-emerald-500 text-emerald-500" />
                  <span>{agent.csatScore} CSAT</span>
                </span>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
