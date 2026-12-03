import React, { useState } from 'react';
import { X, Flag } from 'lucide-react';
import {
  CreateFeatureFlagPayload,
  EnvironmentItem,
} from '../../../types/system-admin-features.types';

interface Props {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: (payload: CreateFeatureFlagPayload) => Promise<unknown>;
  environments?: EnvironmentItem[];
}

export const CreateFeatureFlagDrawer: React.FC<Props> = ({
  isOpen,
  onClose,
  onSubmit,
  environments = [],
}) => {
  const [name, setName] = useState('');
  const [flagKey, setFlagKey] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState('CORE');
  const [environment, setEnvironment] = useState('ALL');
  const [rolloutPercentage, setRolloutPercentage] = useState(100);
  const [submitting, setSubmitting] = useState(false);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!flagKey.trim() || !name.trim()) return;
    setSubmitting(true);
    try {
      await onSubmit({
        name: name.trim(),
        flagKey: flagKey.trim(),
        description: description.trim(),
        category,
        environment,
        rolloutPercentage,
        enabled: true,
      });
      onClose();
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-slate-900/40 backdrop-blur-xs">
      <div className="w-full max-w-md bg-white h-full shadow-2xl flex flex-col animate-in slide-in-from-right duration-200">
        <div className="p-5 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="p-2 bg-blue-50 text-blue-600 rounded-xl">
              <Flag className="w-4 h-4" />
            </div>
            <div>
              <h3 className="font-bold text-sm text-slate-900">Create New Feature Flag</h3>
              <p className="text-xs text-slate-500">Register a runtime toggle in the catalog</p>
            </div>
          </div>
          <button type="button" onClick={onClose} className="p-1 rounded-lg text-slate-400 hover:text-slate-600">
            <X className="w-5 h-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="flex-1 overflow-y-auto p-5 space-y-4 text-xs">
          <div>
            <label className="font-bold text-slate-700 block mb-1">Flag Name</label>
            <input
              type="text"
              required
              value={name}
              onChange={(e) => {
                setName(e.target.value);
                if (!flagKey) setFlagKey(e.target.value.toLowerCase().replace(/[^a-z0-9]+/g, '-'));
              }}
              placeholder="e.g. Instant AI Resume Matching"
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-500/20"
            />
          </div>

          <div>
            <label className="font-bold text-slate-700 block mb-1">Unique Key (Flag Key)</label>
            <input
              type="text"
              required
              value={flagKey}
              onChange={(e) => setFlagKey(e.target.value.toLowerCase().replace(/[^a-z0-9_-]+/g, '-'))}
              placeholder="e.g. feat-ai-resume-v2"
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none focus:ring-2 focus:ring-blue-500/20"
            />
          </div>

          <div>
            <label className="font-bold text-slate-700 block mb-1">Category</label>
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value)}
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
            >
              <option value="CORE">CORE (System Platform)</option>
              <option value="BILLING">BILLING (Monetization & Plans)</option>
              <option value="EXPERIMENT">EXPERIMENT (A/B Test)</option>
              <option value="BETA">BETA (Early Access)</option>
              <option value="OPS">OPS (Infrastructure & Diagnostics)</option>
              <option value="SECURITY">SECURITY (Guardrails & RBAC)</option>
            </select>
          </div>

          <div>
            <label className="font-bold text-slate-700 block mb-1">Environment Target</label>
            <select
              value={environment}
              onChange={(e) => setEnvironment(e.target.value)}
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
            >
              <option value="ALL">All Environments (Universal)</option>
              {environments.map((env) => (
                <option key={env.id} value={env.key}>
                  {env.name} ({env.key})
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="font-bold text-slate-700 block mb-1">
              Initial Rollout Percentage: {rolloutPercentage}%
            </label>
            <input
              type="range"
              min="0"
              max="100"
              step="5"
              value={rolloutPercentage}
              onChange={(e) => setRolloutPercentage(Number(e.target.value))}
              className="w-full accent-blue-600"
            />
          </div>

          <div>
            <label className="font-bold text-slate-700 block mb-1">Description</label>
            <textarea
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="What functionality does this flag gate? Who owns it?"
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-500/20"
            />
          </div>

          <div className="pt-4 border-t border-slate-100 flex items-center justify-end gap-2">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 text-xs font-semibold rounded-xl border border-slate-200 text-slate-600 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="px-4 py-2 text-xs font-semibold rounded-xl bg-blue-600 hover:bg-blue-700 text-white shadow-xs shadow-blue-600/20 disabled:opacity-50"
            >
              {submitting ? 'Registering…' : 'Create Flag'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
