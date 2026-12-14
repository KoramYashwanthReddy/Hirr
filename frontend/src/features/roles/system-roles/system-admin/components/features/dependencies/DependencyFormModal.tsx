import React, { useState, useEffect } from 'react';
import { X, Plus, ShieldCheck, AlertTriangle } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { FeatureDependencyItem, FeatureFlagItem } from '../../../types/system-admin-features.types';
import type { DependencyValidationResult } from '../../../types/system-admin-features-extra.types';

interface Props {
  isOpen: boolean;
  onClose: () => void;
  onCreate: (payload: { dependentFlagId: number; requiredFlagId: number; description?: string }) => Promise<FeatureDependencyItem | null>;
}

export const DependencyFormModal: React.FC<Props> = ({ isOpen, onClose, onCreate }) => {
  const [features, setFeatures] = useState<FeatureFlagItem[]>([]);
  const [dependentFlagId, setDependentFlagId] = useState<number>(0);
  const [requiredFlagId, setRequiredFlagId] = useState<number>(0);
  const [description, setDescription] = useState('');
  const [validation, setValidation] = useState<DependencyValidationResult | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    setValidation(null);
    setDescription('');
    systemAdminFeaturesApi.getFeatures({ size: 100 }).then((res) => {
      setFeatures(res.content);
      if (res.content.length >= 2) {
        setDependentFlagId(res.content[0].id);
        setRequiredFlagId(res.content[1].id);
      }
    }).catch(() => {});
  }, [isOpen]);

  if (!isOpen) return null;

  const checkCycles = async () => {
    if (!dependentFlagId || !requiredFlagId) return;
    const res = await systemAdminFeaturesApi.validateDependency(dependentFlagId, requiredFlagId);
    setValidation(res);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      const res = await onCreate({ dependentFlagId, requiredFlagId, description: description.trim() || undefined });
      if (res) onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-lg bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <h2 className="text-sm font-bold text-slate-900">Add Flag Dependency</h2>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <form onSubmit={handleSubmit} className="p-6 space-y-4 text-xs">
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Dependent Flag (Child)</label>
            <select required value={dependentFlagId} onChange={(e) => { setDependentFlagId(Number(e.target.value)); setValidation(null); }} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
              {features.map((f) => <option key={f.id} value={f.id}>{f.name} ({f.flagKey})</option>)}
            </select>
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Required Upstream Flag (Prerequisite)</label>
            <select required value={requiredFlagId} onChange={(e) => { setRequiredFlagId(Number(e.target.value)); setValidation(null); }} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
              {features.map((f) => <option key={f.id} value={f.id}>{f.name} ({f.flagKey})</option>)}
            </select>
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Description</label>
            <textarea rows={2} value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Why is the prerequisite required?" className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>

          {validation && (
            <div className={`p-3 rounded-xl border flex items-start gap-2 ${validation.valid ? 'bg-emerald-50 border-emerald-200 text-emerald-800' : 'bg-rose-50 border-rose-200 text-rose-800'}`}>
              {validation.valid ? <ShieldCheck className="w-4 h-4 shrink-0 mt-0.5" /> : <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />}
              <div>
                <div className="font-bold">{validation.valid ? 'Graph Valid (Acyclic)' : 'Cycle or Invalid Link Detected'}</div>
                <p>{validation.message}</p>
              </div>
            </div>
          )}

          <div className="pt-2 flex justify-between gap-2">
            <button type="button" onClick={checkCycles} className="px-3.5 py-2 rounded-xl border border-slate-200 text-slate-700 font-semibold hover:bg-slate-50 cursor-pointer">
              Check for Cycles
            </button>
            <div className="flex gap-2">
              <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-slate-700 cursor-pointer">Cancel</button>
              <button type="submit" disabled={saving} className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50 cursor-pointer">
                <Plus className="w-3.5 h-3.5" /> {saving ? 'Creating...' : 'Create Dependency'}
              </button>
            </div>
          </div>
        </form>
      </div>
    </div>
  );
};
