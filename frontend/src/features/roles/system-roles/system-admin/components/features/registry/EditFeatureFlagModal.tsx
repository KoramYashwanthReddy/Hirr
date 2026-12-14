import React, { useState, useEffect } from 'react';
import { X, Save } from 'lucide-react';
import type { FeatureFlagItem, EnvironmentItem } from '../../../types/system-admin-features.types';
import type { UpdateFeatureFlagPayload } from '../../../types/system-admin-features-extra.types';

interface Props {
  flag: FeatureFlagItem | null;
  environments: EnvironmentItem[];
  onClose: () => void;
  onSave: (id: number, payload: UpdateFeatureFlagPayload) => Promise<FeatureFlagItem | null>;
}

export const EditFeatureFlagModal: React.FC<Props> = ({ flag, environments, onClose, onSave }) => {
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState('');
  const [owner, setOwner] = useState('');
  const [environment, setEnvironment] = useState('');
  const [rolloutPercentage, setRolloutPercentage] = useState(100);
  const [tags, setTags] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!flag) return;
    setName(flag.name);
    setDescription(flag.description || flag.desc || '');
    setCategory(flag.category || '');
    setOwner(flag.owner || '');
    setEnvironment(flag.environment || flag.env || '');
    setRolloutPercentage(flag.rolloutPercentage ?? (flag.enabled ? 100 : 0));
    setTags(flag.tags || '');
  }, [flag]);

  if (!flag) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      const updated = await onSave(flag.id, {
        name: name.trim(),
        description: description.trim() || undefined,
        category,
        owner: owner.trim() || undefined,
        environment,
        rolloutPercentage,
        tags: tags.trim() || undefined,
        version: flag.version,
      });
      if (updated) onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-lg bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <div>
            <h2 className="text-sm font-bold text-slate-900">Edit Feature Flag</h2>
            <p className="font-mono text-[11px] text-slate-500 mt-0.5">{flag.flagKey}</p>
          </div>
          <button type="button" onClick={onClose} aria-label="Close edit modal" className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4 text-xs">
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Display Name</label>
            <input required value={name} onChange={(e) => setName(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-500/20" />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Category</label>
              <input required value={category} onChange={(e) => setCategory(e.target.value)} placeholder="Category code" className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white" />
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Environment</label>
              <select value={environment} onChange={(e) => setEnvironment(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                <option value="">All Environments</option>
                {environments.map((env) => <option key={env.id} value={env.key}>{env.name}</option>)}
              </select>
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Owner</label>
              <input value={owner} onChange={(e) => setOwner(e.target.value)} placeholder="team@hirr.app" className="w-full px-3 py-2 rounded-xl border border-slate-200" />
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Rollout ({rolloutPercentage}%)</label>
              <input type="range" min={0} max={100} value={rolloutPercentage} onChange={(e) => setRolloutPercentage(Number(e.target.value))} className="w-full mt-2 accent-blue-600" />
            </div>
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Tags (comma-separated)</label>
            <input value={tags} onChange={(e) => setTags(e.target.value)} placeholder="enterprise, ai, billing" className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Description</label>
            <textarea rows={3} value={description} onChange={(e) => setDescription(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-slate-700 hover:bg-slate-50 cursor-pointer">Cancel</button>
            <button type="submit" disabled={saving} className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50 cursor-pointer">
              <Save className="w-3.5 h-3.5" /> {saving ? 'Saving...' : 'Save Changes'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
