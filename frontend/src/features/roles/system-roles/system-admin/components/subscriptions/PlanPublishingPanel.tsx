import React from 'react';
import { CheckCircle2, Rocket, Archive, GitBranch } from 'lucide-react';
import { PlanReleaseItem } from '../../api/system-admin-publishing.api';

export interface PlanPublishingPanelProps {
  releases: PlanReleaseItem[];
  onAction: (planId: number | string, versionId: number | string, action: 'validate' | 'publish' | 'deprecate') => void;
}

export const PlanPublishingPanel: React.FC<PlanPublishingPanelProps> = ({ releases, onAction }) => (
  <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-4">
    <div className="flex items-center justify-between">
      <p className="text-xs font-bold text-slate-700 uppercase tracking-wide">Plan Version Releases &amp; Safety Gates</p>
      <span className="text-[11px] font-mono text-slate-500">{releases.length} version(s)</span>
    </div>
    {releases.length === 0 ? (
      <div className="py-12 text-center text-xs text-slate-500">
        <GitBranch className="w-8 h-8 text-slate-300 mx-auto mb-2" />
        No draft or scheduled plan releases found.
      </div>
    ) : (
      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
              <th className="py-2.5 pr-4">Plan</th>
              <th className="py-2.5 pr-4">Version</th>
              <th className="py-2.5 pr-4">Validation</th>
              <th className="py-2.5 pr-4">Status</th>
              <th className="py-2.5 pr-4">Scheduled</th>
              <th className="py-2.5 text-right">Release Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {releases.map((rel) => (
              <tr key={rel.id} className="hover:bg-slate-50/70">
                <td className="py-3 pr-4 font-semibold text-slate-900">{rel.planName}</td>
                <td className="py-3 pr-4 font-mono text-slate-700">{rel.versionNumber}</td>
                <td className="py-3 pr-4 font-mono text-slate-600">{rel.validationStatus}</td>
                <td className="py-3 pr-4">
                  <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${
                    rel.status === 'PUBLISHED' ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : rel.status === 'DRAFT' ? 'bg-blue-50 text-blue-700 border-blue-200'
                    : 'bg-slate-100 text-slate-600 border-slate-200'
                  }`}>
                    {rel.status}
                  </span>
                </td>
                <td className="py-3 pr-4 font-mono text-slate-500">{rel.scheduledAt || rel.updatedAt}</td>
                <td className="py-3 text-right">
                  <div className="inline-flex items-center gap-1">
                    <button type="button" onClick={() => onAction(rel.planId, rel.id, 'validate')} title="Validate Draft" className="p-1.5 rounded-lg bg-blue-50 text-blue-700 hover:bg-blue-100 cursor-pointer"><CheckCircle2 className="w-3.5 h-3.5" /></button>
                    {rel.status !== 'PUBLISHED' && (
                      <button type="button" onClick={() => onAction(rel.planId, rel.id, 'publish')} title="Publish Version" className="p-1.5 rounded-lg bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer"><Rocket className="w-3.5 h-3.5" /></button>
                    )}
                    {rel.status === 'PUBLISHED' && (
                      <button type="button" onClick={() => onAction(rel.planId, rel.id, 'deprecate')} title="Deprecate Version" className="p-1.5 rounded-lg bg-amber-50 text-amber-700 hover:bg-amber-100 cursor-pointer"><Archive className="w-3.5 h-3.5" /></button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    )}
  </div>
);
