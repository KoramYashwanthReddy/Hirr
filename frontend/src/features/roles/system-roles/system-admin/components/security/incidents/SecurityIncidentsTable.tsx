import React from 'react';
import { SecurityIncident, IncidentSummary } from '../../../types/system-admin-security.types';
import { ShieldAlert, AlertCircle, PlayCircle, ShieldCheck } from 'lucide-react';

interface Props {
  summary: IncidentSummary | null;
  incidents: SecurityIncident[];
  loading: boolean;
  onTransition: (ref: string, state: string, reason: string) => Promise<void>;
  onContain: (ref: string, actionType: string, target: string) => Promise<void>;
}

export const SecurityIncidentsTable: React.FC<Props> = ({
  summary,
  incidents,
  loading,
  onTransition,
  onContain,
}) => {
  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">ACTIVE INCIDENTS</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-rose-600">{summary?.activeIncidents ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">Severity 1–4 triaged</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">SEV1 CRITICAL</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-slate-900">{summary?.sev1Incidents ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">Immediate response required</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">CONTAINMENT PENDING</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-amber-600">{summary?.pendingContainmentActions ?? 0}</div>
          <p className="text-xs text-slate-500 mt-1">Active threat isolation pending</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/90 shadow-xs">
          <span className="text-[11px] font-bold tracking-wider text-slate-500 uppercase">MEAN TIME TO CONTAIN</span>
          <div className="mt-2 text-2xl font-bold font-space-grotesk text-blue-600">
            {summary?.meanTimeToContainMinutes ? `${summary.meanTimeToContainMinutes.toFixed(1)}m` : '0m'}
          </div>
          <p className="text-xs text-slate-500 mt-1">SLA target &lt; 15 mins</p>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs overflow-hidden">
        <div className="p-5 border-b border-slate-100 flex items-center justify-between">
          <div>
            <h2 className="text-base font-bold text-slate-900 flex items-center gap-2">
              <ShieldAlert className="w-4 h-4 text-rose-600" />
              Security Incidents &amp; Active Threat Log
            </h2>
            <p className="text-xs text-slate-500 mt-0.5">
              Live SOC incident feed, containment workflows, and audit-logged lifecycle transitions
            </p>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="bg-slate-50/75 border-b border-slate-200 text-[11px] font-bold text-slate-600 uppercase tracking-wider">
                <th className="py-3 px-4">Reference / Title</th>
                <th className="py-3 px-4">Severity</th>
                <th className="py-3 px-4">Status</th>
                <th className="py-3 px-4">Category</th>
                <th className="py-3 px-4">Detected</th>
                <th className="py-3 px-4 text-right">Containment / Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-xs">
              {loading ? (
                <tr><td colSpan={6} className="py-8 text-center text-slate-400">Loading incident data...</td></tr>
              ) : incidents.length === 0 ? (
                <tr><td colSpan={6} className="py-8 text-center text-slate-400">No open security incidents. System operating normally.</td></tr>
              ) : (
                incidents.map((inc) => (
                  <tr key={inc.reference} className="hover:bg-slate-50/50 transition-colors">
                    <td className="py-3.5 px-4">
                      <div className="font-semibold text-slate-900">{inc.title}</div>
                      <div className="text-[11px] font-mono text-slate-400">{inc.reference}</div>
                    </td>
                    <td className="py-3.5 px-4">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${inc.severity === 'SEV1' ? 'bg-rose-50 text-rose-700 border-rose-200' : 'bg-amber-50 text-amber-700 border-amber-200'}`}>
                        {inc.severity}
                      </span>
                    </td>
                    <td className="py-3.5 px-4 font-semibold text-slate-700">{inc.status}</td>
                    <td className="py-3.5 px-4 font-mono text-slate-500 text-[11px]">{inc.category}</td>
                    <td className="py-3.5 px-4 text-slate-500 text-[11px]">{new Date(inc.detectedAt).toLocaleDateString()}</td>
                    <td className="py-3.5 px-4 text-right space-x-2">
                      {inc.status !== 'CONTAINED' && inc.status !== 'RESOLVED' && (
                        <button
                          type="button"
                          onClick={() => onContain(inc.reference, 'ISOLATE_TENANT', 'CompanyTenant')}
                          className="px-2.5 py-1 text-[11px] font-semibold rounded-lg bg-rose-50 text-rose-700 hover:bg-rose-100 border border-rose-200 cursor-pointer"
                        >
                          Contain
                        </button>
                      )}
                      {inc.status !== 'RESOLVED' && (
                        <button
                          type="button"
                          onClick={() => onTransition(inc.reference, 'RESOLVED', 'Resolved via SOC Console')}
                          className="px-2.5 py-1 text-[11px] font-semibold rounded-lg bg-blue-50 text-blue-700 hover:bg-blue-100 border border-blue-200 cursor-pointer"
                        >
                          Resolve
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
