import React, { useState, useEffect } from 'react';
import { X, Save } from 'lucide-react';
import { systemAdminFeaturesApi } from '../../../api/system-admin-features.api';
import type { FeatureScheduleItem, FeatureFlagItem, EnvironmentItem } from '../../../types/system-admin-features.types';
import type { CreateFeatureSchedulePayload } from '../../../types/system-admin-features-extra.types';

interface Props {
  isOpen: boolean;
  editing: FeatureScheduleItem | null;
  onClose: () => void;
  onCreate: (payload: CreateFeatureSchedulePayload) => Promise<FeatureScheduleItem | null>;
  onUpdate: (id: number, payload: Partial<CreateFeatureSchedulePayload>) => Promise<FeatureScheduleItem | null>;
}

export const ScheduleFormModal: React.FC<Props> = ({ isOpen, editing, onClose, onCreate, onUpdate }) => {
  const [features, setFeatures] = useState<FeatureFlagItem[]>([]);
  const [environments, setEnvironments] = useState<EnvironmentItem[]>([]);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [operationType, setOperationType] = useState<FeatureScheduleItem['operationType']>('FEATURE_ACTIVATE');
  const [featureFlagId, setFeatureFlagId] = useState<number>(0);
  const [environmentId, setEnvironmentId] = useState<string>('');
  const [scheduledTime, setScheduledTime] = useState('');
  const [timezone, setTimezone] = useState(Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC');
  const [maxRetries, setMaxRetries] = useState(3);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!isOpen) return;
    if (editing) {
      setName(editing.name);
      setDescription(editing.description || '');
      setOperationType(editing.operationType);
      setFeatureFlagId(editing.featureFlagId);
      setEnvironmentId(editing.environmentId ? String(editing.environmentId) : '');
      setScheduledTime(editing.scheduledTime ? editing.scheduledTime.slice(0, 16) : '');
      setTimezone(editing.timezone || 'UTC');
      setMaxRetries(editing.maxRetries ?? 3);
    } else {
      setName('');
      setDescription('');
      setOperationType('FEATURE_ACTIVATE');
      setEnvironmentId('');
      setScheduledTime('');
      setMaxRetries(3);
    }
    Promise.all([
      systemAdminFeaturesApi.getFeatures({ size: 100 }),
      systemAdminFeaturesApi.getEnvironments(),
    ]).then(([fRes, envRes]) => {
      setFeatures(fRes.content);
      setEnvironments(envRes);
      if (!editing && fRes.content.length > 0) setFeatureFlagId(fRes.content[0].id);
    }).catch(() => {});
  }, [isOpen, editing]);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      const payload: CreateFeatureSchedulePayload = {
        name: name.trim(),
        description: description.trim() || undefined,
        operationType,
        featureFlagId,
        environmentId: environmentId ? Number(environmentId) : undefined,
        scheduledTime: scheduledTime ? new Date(scheduledTime).toISOString() : undefined,
        timezone,
        maxRetries,
        initialStatus: 'SCHEDULED',
      };
      const res = editing ? await onUpdate(editing.id, payload) : await onCreate(payload);
      if (res) onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-lg bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <h2 className="text-sm font-bold text-slate-900">{editing ? 'Edit Scheduled Change' : 'Schedule Feature Change'}</h2>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <form onSubmit={handleSubmit} className="p-6 space-y-3.5 text-xs">
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Schedule Name</label>
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g., Launch Q4 AI Search" className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Operation Type</label>
              <select value={operationType} onChange={(e) => setOperationType(e.target.value as FeatureScheduleItem['operationType'])} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                <option value="FEATURE_ACTIVATE">FEATURE_ACTIVATE</option>
                <option value="FEATURE_DEACTIVATE">FEATURE_DEACTIVATE</option>
                <option value="ROLLOUT_PERCENTAGE_UPDATE">ROLLOUT_PERCENTAGE_UPDATE</option>
                <option value="ENVIRONMENT_CONFIG_UPDATE">ENVIRONMENT_CONFIG_UPDATE</option>
                <option value="ROLLOUT_STATUS_CHANGE">ROLLOUT_STATUS_CHANGE</option>
              </select>
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Feature Flag</label>
              <select required value={featureFlagId} onChange={(e) => setFeatureFlagId(Number(e.target.value))} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                {features.map((f) => <option key={f.id} value={f.id}>{f.name} ({f.flagKey})</option>)}
              </select>
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Environment (optional)</label>
              <select value={environmentId} onChange={(e) => setEnvironmentId(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white">
                <option value="">Global / Default</option>
                {environments.map((env) => <option key={env.id} value={env.id}>{env.name}</option>)}
              </select>
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Max Retries</label>
              <input type="number" min={0} max={10} value={maxRetries} onChange={(e) => setMaxRetries(Number(e.target.value))} className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Execution Time</label>
              <input required type="datetime-local" value={scheduledTime} onChange={(e) => setScheduledTime(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200" />
            </div>
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Timezone</label>
              <input value={timezone} onChange={(e) => setTimezone(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
            </div>
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Notes</label>
            <textarea rows={2} value={description} onChange={(e) => setDescription(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-slate-700 cursor-pointer">Cancel</button>
            <button type="submit" disabled={saving} className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50 cursor-pointer">
              <Save className="w-3.5 h-3.5" /> {saving ? 'Saving...' : editing ? 'Update Schedule' : 'Schedule Release'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
