import React, { useState } from 'react';
import { X, FlaskConical, ShieldCheck, ShieldAlert } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { TargetingEvaluationResult } from '../../../types/system-admin-features-extra.types';

interface Props {
  isOpen: boolean;
  featureId: number | null;
  environmentId: number | null;
  onClose: () => void;
}

export const TargetingPreviewModal: React.FC<Props> = ({ isOpen, featureId, environmentId, onClose }) => {
  const [companyId, setCompanyId] = useState('');
  const [userId, setUserId] = useState('');
  const [role, setRole] = useState('');
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<TargetingEvaluationResult | null>(null);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen || !featureId || !environmentId) return null;

  const handleRun = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const res = await systemAdminFeaturesApi.previewTargeting(featureId, environmentId, {
        companyId: companyId ? Number(companyId) : undefined,
        userId: userId ? Number(userId) : undefined,
        role: role.trim() || undefined,
      });
      setResult(res);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Targeting preview failed.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <FlaskConical className="w-4 h-4 text-indigo-600" />
            <h2 className="text-sm font-bold text-slate-900">Preview Targeting Evaluation</h2>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <form onSubmit={handleRun} className="p-6 space-y-3 text-xs">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Company ID</label>
              <input type="number" value={companyId} onChange={(e) => setCompanyId(e.target.value)} placeholder="e.g., 101" className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">User ID</label>
              <input type="number" value={userId} onChange={(e) => setUserId(e.target.value)} placeholder="e.g., 55" className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
            </div>
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Role (optional)</label>
            <input value={role} onChange={(e) => setRole(e.target.value)} placeholder="e.g., COMPANY_ADMIN" className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
          </div>

          {error && <p role="alert" className="p-2.5 rounded-xl bg-rose-50 text-rose-700 border border-rose-200">{error}</p>}

          {result && (
            <div className={`p-3.5 rounded-xl border ${result.eligible ? 'bg-emerald-50 border-emerald-200' : 'bg-rose-50 border-rose-200'}`}>
              <div className="flex items-center gap-2 font-bold">
                {result.eligible ? <ShieldCheck className="w-4 h-4 text-emerald-600" /> : <ShieldAlert className="w-4 h-4 text-rose-600" />}
                <span>{result.outcome} ({result.eligible ? 'Eligible' : 'Excluded'})</span>
              </div>
              <p className="mt-1 text-slate-700">{result.reason}</p>
              {result.matchedRuleName && <p className="mt-0.5 text-slate-500">Matched Rule: <strong>{result.matchedRuleName}</strong></p>}
            </div>
          )}

          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-slate-700 cursor-pointer">Close</button>
            <button type="submit" disabled={loading} className="px-4 py-2 rounded-xl bg-indigo-600 text-white font-semibold hover:bg-indigo-700 disabled:opacity-50 cursor-pointer">
              {loading ? 'Testing...' : 'Run Preview'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
