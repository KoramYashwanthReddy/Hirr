import React, { useEffect, useState } from 'react';
import { X, Check, Send, Rocket, RotateCcw, Archive, ShieldCheck } from 'lucide-react';
import { systemAdminPlanGovernanceApi } from '../../api/system-admin-plan-governance.api';
import { PlanVersionDiffResult, PlanVersionRecord } from '../../types/system-admin-plan-builder.types';

export interface PlanVersionGovernanceModalProps {
  isOpen: boolean;
  planId: number | null;
  planName: string;
  onClose: () => void;
  onChanged: () => void;
}

export const PlanVersionGovernanceModal: React.FC<PlanVersionGovernanceModalProps> = ({
  isOpen,
  planId,
  planName,
  onClose,
  onChanged,
}) => {
  const [versions, setVersions] = useState<PlanVersionRecord[]>([]);
  const [diff, setDiff] = useState<PlanVersionDiffResult | null>(null);
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState<string | null>(null);

  const load = async () => {
    if (!planId) return;
    setLoading(true);
    try {
      setVersions(await systemAdminPlanGovernanceApi.getVersions(planId));
    } catch (e) {
      setMessage(e instanceof Error ? e.message : 'Failed to load versions');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (isOpen && planId) {
      setDiff(null);
      setMessage(null);
      void load();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, planId]);

  if (!isOpen || !planId) return null;

  const runAction = async (versionId: number, action: 'validate' | 'submit' | 'approve' | 'reject' | 'activate' | 'restore' | 'deprecate' | 'retire') => {
    try {
      await systemAdminPlanGovernanceApi.runVersionAction(planId, versionId, action);
      setMessage(`Version ${action} completed.`);
      await load();
      onChanged();
    } catch (e) {
      setMessage(e instanceof Error ? e.message : `Failed to ${action} version`);
    }
  };

  const inspectDiff = async (versionId: number) => {
    try {
      setDiff(await systemAdminPlanGovernanceApi.previewDiff(planId, versionId));
    } catch (e) {
      setMessage(e instanceof Error ? e.message : 'Failed to preview diff');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-2 sm:p-5" role="dialog" aria-modal="true" aria-labelledby="version-gov-title">
      <div className="w-full h-full max-w-7xl rounded-2xl bg-white border border-slate-200 shadow-2xl overflow-hidden flex flex-col">
        <div className="flex items-center justify-between px-5 py-4 border-b border-slate-100">
          <div>
            <h2 id="version-gov-title" className="text-sm font-bold text-slate-900">Version History &amp; Governance — {planName}</h2>
            <p className="text-[11px] text-slate-500">Validate, submit for SoD approval, activate, restore, or deprecate versions.</p>
          </div>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-5 overflow-y-auto space-y-4 text-xs">
          {message && <div className="p-3 rounded-xl bg-blue-50 border border-blue-200 text-blue-900">{message}</div>}

          {loading ? (
            <p className="text-center text-slate-400 py-8">Loading version history…</p>
          ) : (
            <div className="overflow-x-auto border border-slate-200 rounded-xl">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 text-slate-500 uppercase text-[10px]">
                  <tr>
                    <th className="py-2.5 px-3">Version</th>
                    <th className="py-2.5 px-3">Status</th>
                    <th className="py-2.5 px-3">Notes / Author</th>
                    <th className="py-2.5 px-3 text-right">Governance Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {versions.map((v) => (
                    <tr key={v.id}>
                      <td className="py-2.5 px-3 font-mono font-bold">v{v.versionNumber}</td>
                      <td className="py-2.5 px-3"><span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700">{v.status}</span></td>
                      <td className="py-2.5 px-3 text-slate-600">{v.changeNotes || v.createdBy || '—'}</td>
                      <td className="py-2.5 px-3 text-right">
                        <div className="inline-flex items-center gap-1">
                          <button type="button" onClick={() => inspectDiff(v.id)} title="Preview Diff" className="px-2 py-1 rounded bg-slate-100 text-slate-700 font-semibold hover:bg-slate-200 cursor-pointer">Diff</button>
                          <button type="button" onClick={() => runAction(v.id, 'validate')} title="Validate" className="p-1.5 rounded bg-blue-50 text-blue-700 hover:bg-blue-100 cursor-pointer"><ShieldCheck className="w-3.5 h-3.5" /></button>
                          {v.status === 'DRAFT' && <button type="button" onClick={() => runAction(v.id, 'submit')} title="Submit for Approval" className="p-1.5 rounded bg-amber-50 text-amber-700 hover:bg-amber-100 cursor-pointer"><Send className="w-3.5 h-3.5" /></button>}
                          {v.status === 'PENDING_APPROVAL' && <button type="button" onClick={() => runAction(v.id, 'approve')} title="Approve" className="p-1.5 rounded bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer"><Check className="w-3.5 h-3.5" /></button>}
                          {v.status === 'APPROVED' && <button type="button" onClick={() => runAction(v.id, 'activate')} title="Activate" className="p-1.5 rounded bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer"><Rocket className="w-3.5 h-3.5" /></button>}
                          {v.status === 'ACTIVE' && <button type="button" onClick={() => runAction(v.id, 'deprecate')} title="Deprecate" className="p-1.5 rounded bg-amber-50 text-amber-700 hover:bg-amber-100 cursor-pointer"><Archive className="w-3.5 h-3.5" /></button>}
                          {v.status !== 'DRAFT' && <button type="button" onClick={() => runAction(v.id, 'restore')} title="Restore as Draft" className="p-1.5 rounded bg-slate-100 text-slate-700 hover:bg-slate-200 cursor-pointer"><RotateCcw className="w-3.5 h-3.5" /></button>}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {diff && (
            <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-2">
              <p className="font-bold text-slate-800">Version Diff &amp; Impact Preview</p>
              <pre className="text-[11px] font-mono text-slate-700 overflow-x-auto">{JSON.stringify(diff, null, 2)}</pre>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
