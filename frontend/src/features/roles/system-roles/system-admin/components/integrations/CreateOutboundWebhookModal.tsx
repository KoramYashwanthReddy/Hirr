import React, { useState } from 'react';
import { X } from 'lucide-react';

interface Props {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: (payload: { name: string; url: string; events: string; secretToken?: string }) => Promise<unknown>;
}

export const CreateOutboundWebhookModal: React.FC<Props> = ({ isOpen, onClose, onSubmit }) => {
  const [name, setName] = useState('');
  const [url, setUrl] = useState('');
  const [eventsText, setEventsText] = useState('ticket.created, integration.alert');
  const [secretToken, setSecretToken] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim() || !url.trim() || submitting) return;
    setSubmitting(true);
    setError(null);
    try {
      await onSubmit({
        name: name.trim(),
        url: url.trim(),
        events: eventsText.trim() || '*',
        ...(secretToken.trim() ? { secretToken: secretToken.trim() } : {}),
      });
      setName('');
      setUrl('');
      setSecretToken('');
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create webhook');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 backdrop-blur-xs p-4" role="dialog" aria-modal="true" aria-label="Create Outbound Webhook">
      <div className="w-full max-w-lg rounded-2xl bg-white border border-slate-200 shadow-2xl p-6 space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="text-base font-bold text-slate-900">Register Outbound Webhook</h3>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg hover:bg-slate-100 text-slate-500 cursor-pointer"><X className="w-4 h-4" /></button>
        </div>
        {error && <div className="p-3 rounded-lg bg-rose-50 border border-rose-200 text-xs text-rose-800">{error}</div>}
        <form onSubmit={handleSubmit} className="space-y-3 text-xs">
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Webhook Name *</label>
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g. SIEM Event Sink" className="w-full px-3 py-2 rounded-lg border border-slate-200" />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Target HTTPS URL *</label>
            <input required type="url" value={url} onChange={(e) => setUrl(e.target.value)} placeholder="https://example.com/hooks/hyrr" className="w-full px-3 py-2 rounded-lg border border-slate-200 font-mono" />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">Subscribed Events (comma-separated)</label>
            <input value={eventsText} onChange={(e) => setEventsText(e.target.value)} className="w-full px-3 py-2 rounded-lg border border-slate-200 font-mono" />
          </div>
          <div>
            <label className="block font-semibold text-slate-700 mb-1">HMAC Signing Secret (optional)</label>
            <input value={secretToken} onChange={(e) => setSecretToken(e.target.value)} placeholder="Auto-generated if left blank" className="w-full px-3 py-2 rounded-lg border border-slate-200 font-mono" />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={onClose} className="px-3.5 py-2 rounded-lg border border-slate-200 text-slate-700 font-semibold cursor-pointer">Cancel</button>
            <button type="submit" disabled={submitting} className="px-4 py-2 rounded-lg bg-blue-600 hover:bg-blue-700 text-white font-semibold disabled:opacity-50 cursor-pointer">
              {submitting ? 'Creating...' : 'Create Webhook'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
