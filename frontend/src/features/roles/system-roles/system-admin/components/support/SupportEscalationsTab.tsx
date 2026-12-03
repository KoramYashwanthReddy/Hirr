import React from 'react';
import {
  Flame,
  Video,
  ExternalLink,
  ShieldAlert,
  Server,
  Building2,
  Clock,
  CheckCircle,
} from 'lucide-react';
import { MajorIncident } from '../../types/system-admin-support.types';

export interface SupportEscalationsTabProps {
  incidents: MajorIncident[];
}

export const SupportEscalationsTab: React.FC<SupportEscalationsTabProps> = ({
  incidents,
}) => {
  return (
    <div className="space-y-6">
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h2 className="text-sm font-bold text-slate-900 flex items-center gap-2">
            <Flame className="w-4 h-4 text-rose-600" />
            <span>Major Incidents & Escalation Command Center</span>
          </h2>
          <p className="text-xs text-slate-500 mt-1">
            Active P1/P2 incidents require dedicated incident commanders, war room coordination, and continuous tenant status sync.
          </p>
        </div>

        <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-rose-50 text-rose-700 border border-rose-200 text-xs font-bold font-mono shrink-0">
          <Flame className="w-3.5 h-3.5 text-rose-600 animate-pulse" />
          <span>MNC War Room Engine</span>
        </span>
      </div>

      {incidents.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-12 text-center shadow-xs">
          <div className="w-12 h-12 rounded-2xl bg-emerald-50 text-emerald-600 flex items-center justify-center mx-auto mb-3">
            <CheckCircle className="w-6 h-6" />
          </div>
          <h3 className="text-sm font-bold text-slate-900">No Active Major Incidents</h3>
          <p className="text-xs text-slate-500 mt-1 max-w-md mx-auto">
            All enterprise production services, APIs, and identity integrations are currently operating within nominal SLA limits.
          </p>
        </div>
      ) : (
        <div className="space-y-4">
          {incidents.map((inc) => (
            <div
              key={inc.id}
              className="bg-white rounded-2xl border border-slate-200 p-6 shadow-xs space-y-4"
            >
              <div className="flex flex-col md:flex-row md:items-center justify-between gap-3 pb-4 border-b border-slate-100">
                <div className="flex items-center gap-3">
                  <span
                    className={`px-2.5 py-1 rounded-lg text-xs font-mono font-bold ${
                      inc.severity === 'P1_CRITICAL'
                        ? 'bg-rose-600 text-white animate-pulse'
                        : 'bg-amber-500 text-white'
                    }`}
                  >
                    {inc.severity}
                  </span>
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-xs font-mono font-bold text-slate-900">
                        {inc.incidentNumber}
                      </span>
                      <span className="text-slate-300">•</span>
                      <span className="text-xs font-semibold text-rose-700 bg-rose-50 px-2 py-0.5 rounded-full border border-rose-200">
                        Status: {inc.status}
                      </span>
                    </div>
                    <h3 className="text-base font-bold text-slate-900 mt-1">
                      {inc.title}
                    </h3>
                  </div>
                </div>

                <div className="flex items-center gap-2.5 shrink-0">
                  <a
                    href={inc.warRoomBridgeUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold transition-all shadow-xs"
                  >
                    <Video className="w-4 h-4" />
                    <span>Join Live Bridge</span>
                    <ExternalLink className="w-3 h-3 ml-0.5 opacity-80" />
                  </a>
                </div>
              </div>

              <div className="grid grid-cols-1 md:grid-cols-4 gap-4 text-xs">
                <div className="p-3 bg-slate-50 rounded-xl space-y-1">
                  <span className="text-[10px] font-bold text-slate-400 uppercase">Incident Commander</span>
                  <div className="font-semibold text-slate-800">{inc.commanderName}</div>
                </div>

                <div className="p-3 bg-slate-50 rounded-xl space-y-1">
                  <span className="text-[10px] font-bold text-slate-400 uppercase">Impacted Tenants</span>
                  <div className="font-semibold text-rose-700 flex items-center gap-1">
                    <Building2 className="w-3.5 h-3.5" />
                    <span>{inc.impactedEnterpriseTenants} Enterprise Tenants</span>
                  </div>
                </div>

                <div className="p-3 bg-slate-50 rounded-xl space-y-1">
                  <span className="text-[10px] font-bold text-slate-400 uppercase">Affected Services</span>
                  <div className="font-semibold text-slate-800 flex items-center gap-1">
                    <Server className="w-3.5 h-3.5 text-slate-400" />
                    <span>{inc.affectedServices.join(', ')}</span>
                  </div>
                </div>

                <div className="p-3 bg-slate-50 rounded-xl space-y-1">
                  <span className="text-[10px] font-bold text-slate-400 uppercase">Started At</span>
                  <div className="font-semibold text-slate-800 flex items-center gap-1">
                    <Clock className="w-3.5 h-3.5 text-slate-400" />
                    <span>{new Date(inc.startedAt).toLocaleTimeString()}</span>
                  </div>
                </div>
              </div>

              {inc.rootCauseSummary && (
                <div className="p-3 bg-amber-50/50 rounded-xl border border-amber-200/60 text-xs">
                  <strong className="text-amber-900 block mb-0.5">Triage & Root Cause Investigation:</strong>
                  <span className="text-amber-800">{inc.rootCauseSummary}</span>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
