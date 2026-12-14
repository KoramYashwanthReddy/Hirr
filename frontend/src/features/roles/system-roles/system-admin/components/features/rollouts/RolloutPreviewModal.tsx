import React, { useState } from 'react';
import { X, FlaskConical, CheckCircle2, XCircle } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { RolloutItem } from '../../../types/system-admin-features.types';
import type { RolloutPreviewResult } from '../../../types/system-admin-features-extra.types';

interface Props {
  rollout: RolloutItem | null;
  onClose: () => void;
}

export const RolloutPreviewModal: React.FC<Props> = ({ rollout, onClose }) => {
  const [subjectId, setSubjectId] = useState('');
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<RolloutPreviewResult | null>(null);
  const [error, setError] = useState<string | null>(null);

  if (!rollout) return null;

  const runPreview = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!subjectId.trim()) return;
    setLoading(true);
    setError(null);
    try {
      const res = await systemAdminFeaturesApi.previewRollout(rollout.id, {
        subjectId: subjectId.trim(),
        rolloutUnit: rollout.rolloutUnit,
      });
      setResult(res);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Preview failed.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <FlaskConical className="w-4 h-4 text-blue-600" />
            <h2 className="text-sm font-bold text-slate-900">Deterministic Bucket Preview</h2>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>

        <form onSubmit={runPreview} className="p-6 space-y-4 text-xs">
          <div className="p-3 rounded-xl bg-slate-50 border border-slate-200">
            <div className="font-bold text-slate-900">{rollout.name}</div>
            <div className="text-slate-500 mt-0.5">Allocation: {rollout.rolloutPercentage}% • Unit: {rollout.rolloutUnit}</div>
          </div>

          <div>
            <label className="block font-semibold text-slate-700 mb-1">Subject ID ({rollout.rolloutUnit})</label>
            <input required value={subjectId} onChange={(e) => setSubjectId(e.target.value)} placeholder="e.g., 1042 or company-42" className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
          </div>

          {error && <p role="alert" className="p-2.5 rounded-xl bg-rose-50 text-rose-700 border border-rose-200">{error}</p>}

          {result && (
            <div className={`p-3.5 rounded-xl border ${result.eligible ? 'bg-emerald-50 border-emerald-200' : 'bg-slate-50 border-slate-200'}`}>
              <div className="flex items-center gap-2 font-bold">
                {result.eligible ? <CheckCircle2 className="w-4 h-4 text-emerald-600" /> : <XCircle className="w-4 h-4 text-slate-500" />}
                <span>{result.eligible ? 'ELIGIBLE (In Rollout Bucket)' : 'NOT ELIGIBLE (Outside Bucket)'}</span>
              </div>
              <p className="mt-1 text-slate-600">Bucket: <strong className="font-mono">{result.bucket}</strong> / 100 (Threshold: {result.rolloutPercentage}%)</p>
              <p className="mt-0.5 text-slate-500">{result.reason}</p>
            </div>
          )}

          <div className="flex justify-end gap-2">
            <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-slate-700 cursor-pointer">Close</button>
            <button type="submit" disabled={loading} className="px-4 py-2 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50 cursor-pointer">
              {loading ? 'Evaluating...' : 'Evaluate Hash'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
