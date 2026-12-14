import React, { useState, useEffect } from 'react';
import { X, Save } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type {
  RolloutItem, CreateRolloutPayload, FeatureFlagItem, EnvironmentItem,
} from '../../../types/system-admin-features.types';
import type { UpdateRolloutPayload } from '../../../types/system-admin-features-extra.types';

interface Props {
  isOpen: boolean;
  editing: RolloutItem | null;
  onClose: () => void;
  onCreate: (payload: CreateRolloutPayload) => Promise<RolloutItem | null>;
  onUpdate: (id: number, payload: UpdateRolloutPayload) => Promise<RolloutItem | null>;
}

export const RolloutFormModal: React.FC<Props> = ({ isOpen, editing, onClose, onCreate, onUpdate }) => {
  const [features, setFeatures] = useState<FeatureFlagItem[]>([]);
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [featureFlagId, setFeatureFlagId] = useState<number>(0);
  const [environmentId, setEnvironmentId] = useState<number>(0);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [rolloutUnit, setRolloutUnit] = useState<'USER' | 'COMPANY'>('USER');
  const [rolloutPercentage, setRolloutPercentage] = useState(10);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    if (editing) {
      setName(editing.name);
      setDescription(editing.description || '');
      setRolloutUnit(editing.rolloutUnit === 'COMPANY' ? 'COMPANY' : 'USER');
      setRolloutPercentage(editing.rolloutPercentage);
      return;
    }
    setName('');
    setDescription('');
    setRolloutUnit('USER');
    setRolloutPercentage(10);
    Promise.all([
      systemAdminFeaturesApi.getFeatures({ size: 100 }),
      systemAdminFeaturesApi.getEnvironments(),
    ]).then(([fRes, envRes]) => {
      setFeatures(fRes.content);
      setEnvironments(envRes);
      if (fRes.content.length > 0) setFeatureFlagId(fRes.content[0].id);
      if (envRes.length > 0) setEnvironmentId(envRes[0].id);
    }).catch(() => {});
  }, [isOpen, editing]);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      const res = editing
        ? await onUpdate(editing.id, { name: name.trim(), description: description.trim() || undefined, rolloutPercentage, rolloutUnit })
        : await onCreate({ featureFlagId, environmentId, name: name.trim(), description: description.trim() || undefined, rolloutPercentage, rolloutUnit });
      if (res) onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-lg bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <h2 className="text-sm font-bold text-slate-900">{editing ? 'Edit Progressive Rollout' : 'Create Progressive Rollout'}</h2>
          <button type="button" onClick={onClose} aria-label="Close rollout modal" className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <form onSubmit={handleSubmit} className="p-6 space-y-4 text-xs">
          {!editing && (
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block font-semibold text-slate-700 mb-1">Feature Flag</label>
                <select required value={featureFlagId} onChange={(e) => setFeatureFlagId(Number(e.target.value))} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                  {features.map((f) => <option key={f.id} value={f.id}>{f.name} ({f.flagKey})</option>)}
                </select>
              </div>
              <div>
                <label className="block font-semibold text-slate-700 mb-1">Environment</label>
                <select required value={environmentId} onChange={(e) => setEnvironmentId(Number(e.target.value))} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                  {environments.map((env) => <option key={env.id} value={env.id}>{env.name}</option>)}
                </select>
              </div>
            </div>
          )}
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Rollout Plan Name</label>
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g., Phase 1 Canary (10%)" className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Hashing Unit</label>
              <select value={rolloutUnit} onChange={(e) => setRolloutUnit(e.target.value as 'USER' | 'COMPANY')} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                <option value="USER">USER (Per-User Deterministic Hash)</option>
                <option value="COMPANY">COMPANY (Per-Tenant Bucket)</option>
              </select>
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Traffic Allocation ({rolloutPercentage}%)</label>
              <input type="range" min={0} max={100} value={rolloutPercentage} onChange={(e) => setRolloutPercentage(Number(e.target.value))} className="w-full mt-2 accent-emerald-600" />
            </div>
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Description</label>
            <textarea rows={2} value={description} onChange={(e) => setDescription(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-slate-700 cursor-pointer">Cancel</button>
            <button type="submit" disabled={saving} className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50 cursor-pointer">
              <Save className="w-3.5 h-3.5" /> {saving ? 'Saving...' : editing ? 'Update Rollout' : 'Create Rollout'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
