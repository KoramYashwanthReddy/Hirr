import React, { useState } from 'react';
import { X, Stethoscope, CheckCircle2, XCircle } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { CompanyEffectiveFeatureResult } from '../../../types/system-admin-features-extra.types';

interface Props {
  isOpen: boolean;
  onClose: () => void;
}

export const OverrideDiagnosticModal: React.FC<Props> = ({ isOpen, onClose }) => {
  const [companyId, setCompanyId] = useState('');
  const [featureKey, setFeatureKey] = useState('');
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<CompanyEffectiveFeatureResult | null>(null);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen) return null;

  const runCheck = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const res = await systemAdminFeaturesApi.checkCompanyEffectiveFeature(Number(companyId), featureKey.trim());
      setResult(res);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Diagnostic check failed.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Stethoscope className="w-4 h-4 text-blue-600" />
            <h2 className="text-sm font-bold text-slate-900">Effective Tenant Diagnostic</h2>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <form onSubmit={runCheck} className="p-6 space-y-3.5 text-xs">
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Company ID</label>
            <input required type="number" value={companyId} onChange={(e) => setCompanyId(e.target.value)} placeholder="e.g., 101" className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Feature Flag Key</label>
            <input required value={featureKey} onChange={(e) => setFeatureKey(e.target.value)} placeholder="e.g., ai.resume_screening" className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
          </div>
          {error && <p role="alert" className="p-2.5 rounded-xl bg-rose-50 text-rose-700 border border-rose-200">{error}</p>}
          {result && (
            <div className={`p-3.5 rounded-xl border ${result.effectiveEnabled ? 'bg-emerald-50 border-emerald-200' : 'bg-slate-50 border-slate-200'}`}>
              <div className="flex items-center gap-2 font-bold">
                {result.effectiveEnabled ? <CheckCircle2 className="w-4 h-4 text-emerald-600" /> : <XCircle className="w-4 h-4 text-slate-500" />}
                <span>Effective State: {result.effectiveEnabled ? 'ENABLED' : 'DISABLED'}</span>
              </div>
              <p className="mt-1 text-slate-600">Resolution Source: <strong>{result.source}</strong></p>
              {result.reason && <p className="mt-0.5 text-slate-500">{result.reason}</p>}
            </div>
          )}
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-slate-700 cursor-pointer">Close</button>
            <button type="submit" disabled={loading} className="px-4 py-2 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50 cursor-pointer">
              {loading ? 'Checking...' : 'Check Effective State'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
