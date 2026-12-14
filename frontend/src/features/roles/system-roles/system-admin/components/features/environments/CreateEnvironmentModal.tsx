import React, { useState } from 'react';
import { X, Plus } from 'lucide-react';
import type { EnvironmentItem } from '../../../types/system-admin-features.types';
import type { CreateEnvironmentPayload } from '../../../types/system-admin-features-extra.types';

interface Props {
  isOpen: boolean;
  onClose: () => void;
  onCreate: (payload: CreateEnvironmentPayload) => Promise<EnvironmentItem | null>;
}

export const CreateEnvironmentModal: React.FC<Props> = ({ isOpen, onClose, onCreate }) => {
  const [name, setName] = useState('');
  const [key, setKey] = useState('');
  const [description, setDescription] = useState('');
  const [isDefault, setIsDefault] = useState(false);
  const [saving, setSaving] = useState(false);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      const res = await onCreate({
        name: name.trim(),
        key: key.trim().toLowerCase(),
        description: description.trim() || undefined,
        isDefault,
      });
      if (res) {
        setName('');
        setKey('');
        setDescription('');
        setIsDefault(false);
        onClose();
      }
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
      <div className="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-xl overflow-hidden">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between">
          <h2 className="text-sm font-bold text-slate-900">Create Feature Environment</h2>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:bg-slate-100 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        <form onSubmit={handleSubmit} className="p-6 space-y-4 text-xs">
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Environment Name</label>
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g., Staging" className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Environment Key</label>
            <input required value={key} onChange={(e) => setKey(e.target.value)} placeholder="e.g., staging" className="w-full px-3 py-2 rounded-xl border border-slate-200 font-mono" />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Description</label>
            <textarea rows={2} value={description} onChange={(e) => setDescription(e.target.value)} className="w-full px-3 py-2 rounded-xl border border-slate-200" />
          </div>
          <label className="inline-flex items-center gap-2 text-slate-700 cursor-pointer">
            <input type="checkbox" checked={isDefault} onChange={(e) => setIsDefault(e.target.checked)} />
            <span>Set as default fallback environment</span>
          </label>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl border border-slate-200 text-slate-700 cursor-pointer">Cancel</button>
            <button type="submit" disabled={saving} className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50 cursor-pointer">
              <Plus className="w-3.5 h-3.5" /> {saving ? 'Creating...' : 'Create Environment'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
