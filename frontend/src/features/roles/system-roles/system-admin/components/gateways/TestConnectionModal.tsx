import React, { useState } from 'react';
import { X, Activity, CheckCircle2, ShieldCheck } from 'lucide-react';
import { PaymentProviderConfig } from '../../types/system-admin-billing.types';

interface Props {
  provider: PaymentProviderConfig | null;
  onClose: () => void;
  onConfirmTest: (provider: string, keyId?: string, keySecret?: string) => Promise<void>;
}

export const TestConnectionModal: React.FC<Props> = ({ provider, onClose, onConfirmTest }) => {
  if (!provider) return null;

  const [keyId, setKeyId] = useState('');
  const [keySecret, setKeySecret] = useState('');
  const [testing, setTesting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setTesting(true);
    try {
      await onConfirmTest(provider.provider, keyId, keySecret);
      onClose();
    } finally {
      setTesting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-xs">
      <div className="w-full max-w-md bg-white rounded-2xl shadow-2xl border border-slate-200 overflow-hidden animate-in zoom-in-95 duration-150">
        <div className="flex items-center justify-between p-4 border-b border-slate-100 bg-slate-50/50">
          <div className="flex items-center gap-2">
            <div className="w-7 h-7 rounded-lg bg-blue-50 border border-blue-200 flex items-center justify-center text-blue-600">
              <Activity className="w-4 h-4" />
            </div>
            <h3 className="text-sm font-bold text-slate-900">Verify Gateway TLS & API Handshake</h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-5 space-y-4 text-xs">
          <div className="p-3 bg-slate-50 rounded-xl border border-slate-100 space-y-1">
            <p className="font-semibold text-slate-800">{provider.displayName}</p>
            <p className="text-[11px] text-slate-500 font-mono">
              Provider: {provider.provider} · Mode: {provider.environment}
            </p>
          </div>

          <div>
            <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
              Gateway Key ID (Optional Override)
            </label>
            <input
              type="text"
              placeholder={provider.keyIdMasked || 'Default from server vault'}
              value={keyId}
              onChange={(e) => setKeyId(e.target.value)}
              className="w-full px-3 py-2 border border-slate-200 rounded-xl text-slate-800 font-mono text-xs focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
            />
          </div>

          <div>
            <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
              API Key Secret (Optional Override)
            </label>
            <input
              type="password"
              placeholder="Leave blank to use server environment credentials"
              value={keySecret}
              onChange={(e) => setKeySecret(e.target.value)}
              className="w-full px-3 py-2 border border-slate-200 rounded-xl text-slate-800 font-mono text-xs focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
            />
          </div>

          <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2">
            <button
              type="button"
              onClick={onClose}
              disabled={testing}
              className="px-3.5 py-2 rounded-xl text-slate-600 hover:bg-slate-100 font-semibold cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={testing}
              className="px-4 py-2 rounded-xl bg-blue-600 text-white hover:bg-blue-700 font-semibold shadow-xs flex items-center gap-1.5 cursor-pointer"
            >
              <Activity className="w-3.5 h-3.5" />
              {testing ? 'Testing Handshake...' : 'Run Connectivity Test'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
