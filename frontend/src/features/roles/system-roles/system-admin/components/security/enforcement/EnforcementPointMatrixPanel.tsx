import React from 'react';
import { CheckCircle2, AlertCircle } from 'lucide-react';
import type { EnforcementPoint } from '../../../types/enforcement.types';

interface EnforcementPointMatrixPanelProps {
  points: EnforcementPoint[];
}

export const EnforcementPointMatrixPanel: React.FC<EnforcementPointMatrixPanelProps> = ({ points }) => (
  <section aria-labelledby="enforcement-matrix-heading" className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs space-y-4">
    <div>
      <h2 id="enforcement-matrix-heading" className="text-base font-bold font-display text-slate-900">
        Enforcement Point Inventory &amp; Coverage Matrix
      </h2>
      <p className="text-xs text-slate-500">
        Actual discovered controller, service, worker, WebSocket, search, and export enforcement locations.
      </p>
    </div>

    {points.length === 0 ? (
      <p className="rounded-xl border border-dashed border-slate-200 p-6 text-center text-xs text-slate-500">
        No enforcement points discovered for the selected filter.
      </p>
    ) : (
      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-slate-200 bg-slate-50 text-[11px] font-bold uppercase tracking-wider text-slate-600">
              <th className="px-3 py-2.5">Domain</th>
              <th className="px-3 py-2.5">Layer</th>
              <th className="px-3 py-2.5">Resource / Action</th>
              <th className="px-3 py-2.5">Canonical Permission</th>
              <th className="px-3 py-2.5">Location</th>
              <th className="px-3 py-2.5">Status</th>
            </tr>
          </thead>
          <tbody>
            {points.map((ep) => (
              <tr key={ep.id} className="border-b border-slate-100">
                <td className="px-3 py-2.5 font-semibold text-slate-900">{ep.domainId}</td>
                <td className="px-3 py-2.5 font-mono text-slate-600">{ep.layer}</td>
                <td className="px-3 py-2.5 font-mono">{ep.resourceType}.{ep.actionName}</td>
                <td className="px-3 py-2.5 font-mono text-blue-700">{ep.canonicalPermission}</td>
                <td className="px-3 py-2.5 text-slate-600">{ep.location}</td>
                <td className="px-3 py-2.5">
                  {ep.missingEnforcement ? (
                    <span className="inline-flex items-center gap-1 rounded-full border border-rose-200 bg-rose-50 px-2 py-0.5 font-semibold text-rose-800">
                      <AlertCircle className="h-3 w-3" aria-hidden="true" />
                      MISSING
                    </span>
                  ) : ep.enforcedVerified ? (
                    <span className="inline-flex items-center gap-1 rounded-full border border-emerald-200 bg-emerald-50 px-2 py-0.5 font-semibold text-emerald-800">
                      <CheckCircle2 className="h-3 w-3" aria-hidden="true" />
                      VERIFIED
                    </span>
                  ) : (
                    <span className="inline-flex items-center gap-1 rounded-full border border-amber-200 bg-amber-50 px-2 py-0.5 font-semibold text-amber-800">
                      <AlertCircle className="h-3 w-3" aria-hidden="true" />
                      LEGACY_GUARDED
                    </span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    )}
  </section>
);
