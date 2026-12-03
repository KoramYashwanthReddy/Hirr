import React, { useState } from 'react';
import { X, Plus, Sparkles, Mail, AlertCircle } from 'lucide-react';
import { NotificationChannel, CreateTemplatePayload } from '../../types/system-admin-notifications.types';

export interface CreateNotificationTemplateModalProps {
  isOpen: boolean;
  onClose: () => void;
  onCreate: (payload: CreateTemplatePayload) => Promise<boolean>;
}

export const CreateNotificationTemplateModal: React.FC<CreateNotificationTemplateModalProps> = ({
  isOpen, onClose, onCreate,
}) => {
  const [name, setName] = useState('');
  const [templateKey, setTemplateKey] = useState('');
  const [category, setCategory] = useState('GENERAL');
  const [channel, setChannel] = useState<NotificationChannel>('EMAIL');
  const [subject, setSubject] = useState('');
  const [body, setBody] = useState('');
  const [variables, setVariables] = useState<string[]>(['user_name']);
  const [newVar, setNewVar] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  if (!isOpen) return null;

  const insertVariable = (v: string) => {
    const token = `{{${v}}}`;
    setBody((prev) => (prev ? `${prev} ${token}` : token));
  };

  const handleAddVariable = (e: React.FormEvent) => {
    e.preventDefault();
    const clean = newVar.trim().replace(/[{}]/g, '');
    if (clean && !variables.includes(clean)) {
      setVariables([...variables, clean]);
      setNewVar('');
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim() || !subject.trim() || !body.trim()) {
      setErrorMsg('Template name, subject line, and body content are required.');
      return;
    }
    setIsSubmitting(true);
    setErrorMsg(null);
    try {
      const generatedKey = templateKey.trim() || `NOTIF-TMPL-${name.trim().toUpperCase().replace(/[^A-Z0-9]/g, '-')}`;
      const ok = await onCreate({
        name: name.trim(), templateKey: generatedKey, category, channel,
        subject: subject.trim(), body: body.trim(), variables,
      });
      if (ok) onClose();
      else setErrorMsg('Could not register notification template. Check values.');
    } catch {
      setErrorMsg('An unexpected error occurred while saving.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-4 overflow-y-auto animate-in fade-in duration-150">
      <div className="relative w-full max-w-2xl bg-white rounded-3xl border border-slate-200 shadow-2xl overflow-hidden my-8">
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between bg-slate-50/70">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-xl bg-blue-50 text-blue-600 border border-blue-200">
              <Mail className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-sm font-bold text-slate-900 font-display">Create Production Notification Template</h3>
              <p className="text-[11px] font-mono text-slate-500">Register dynamic responsive notification layout</p>
            </div>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 text-slate-400 hover:text-slate-600 rounded-lg hover:bg-slate-100 transition-colors">
            <X className="w-5 h-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4">
          {errorMsg && (
            <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs font-semibold flex items-center gap-2">
              <AlertCircle className="w-4 h-4 shrink-0" />
              <span>{errorMsg}</span>
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Template Name</label>
              <input
                type="text" value={name} onChange={(e) => setName(e.target.value)} required
                placeholder="e.g. Password Reset Request"
                className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Channel Transport</label>
              <select
                value={channel} onChange={(e) => setChannel(e.target.value as NotificationChannel)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
              >
                <option value="EMAIL">EMAIL (SMTP / SES)</option>
                <option value="IN_APP">IN_APP (Realtime SSE)</option>
                <option value="SMS">SMS Gateway</option>
                <option value="WEBHOOK">WEBHOOK Dispatch</option>
              </select>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Template Key (Optional)</label>
              <input
                type="text" value={templateKey} onChange={(e) => setTemplateKey(e.target.value)}
                placeholder="e.g. NOTIF-TMPL-PWD-RESET"
                className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Category</label>
              <select
                value={category} onChange={(e) => setCategory(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
              >
                <option value="GENERAL">GENERAL</option>
                <option value="SECURITY">SECURITY</option>
                <option value="COMPLIANCE">COMPLIANCE</option>
                <option value="BILLING">BILLING</option>
                <option value="OPERATIONS">OPERATIONS</option>
              </select>
            </div>
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Subject Line</label>
            <input
              type="text" value={subject} onChange={(e) => setSubject(e.target.value)} required
              placeholder="e.g. Action Required: Verify your security session for {{user_name}}"
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Email / Alert Body Template</label>
            <textarea
              rows={4} value={body} onChange={(e) => setBody(e.target.value)} required
              placeholder="Enter message template body with {{variables}}..."
              className="w-full p-3 rounded-xl border border-slate-200 text-xs font-mono leading-relaxed focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
            />
          </div>

          <div>
            <label className="block text-[11px] font-mono uppercase text-slate-500 font-semibold mb-1.5">
              Available Variables
            </label>
            <div className="flex flex-wrap items-center gap-1.5">
              {variables.map((v) => (
                <button
                  key={v} type="button" onClick={() => insertVariable(v)}
                  className="px-2.5 py-1 rounded-lg bg-blue-50 hover:bg-blue-100 text-blue-700 border border-blue-200 text-[10px] font-mono flex items-center gap-1 transition-colors"
                >
                  <Sparkles className="w-2.5 h-2.5 text-blue-500" />
                  {`{{${v}}}`}
                  <span onClick={(e) => { e.stopPropagation(); setVariables(variables.filter((i) => i !== v)); }} className="ml-1 text-blue-400 hover:text-rose-600">×</span>
                </button>
              ))}
            </div>
            <div className="mt-2 flex items-center gap-2">
              <input
                type="text" value={newVar} onChange={(e) => setNewVar(e.target.value)}
                placeholder="Variable (e.g. session_id)"
                className="px-2.5 py-1 text-xs border border-slate-200 rounded-lg font-mono focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
              />
              <button type="button" onClick={handleAddVariable} className="px-2.5 py-1 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded-lg text-xs font-medium transition-colors">
                + Add
              </button>
            </div>
          </div>

          <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2.5">
            <button
              type="button" onClick={onClose} disabled={isSubmitting}
              className="px-4 py-2 rounded-xl text-xs font-semibold text-slate-600 hover:bg-slate-100 transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit" disabled={isSubmitting}
              className="px-5 py-2 rounded-xl text-xs font-semibold text-white bg-blue-600 hover:bg-blue-700 disabled:opacity-50 transition-colors inline-flex items-center gap-1.5 shadow-xs"
            >
              <Plus className="w-3.5 h-3.5" />
              {isSubmitting ? 'Registering...' : 'Register Template'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
