import React, { useEffect, useState } from 'react';
import { Plug, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { IntegrationProvider, WizardRequirements } from '../../types/company-integrations.types';

export interface IntegrationConnectModalProps {
  provider: IntegrationProvider | null;
  onLoadRequirements: (providerId: string) => Promise<WizardRequirements>;
  onConnect: (providerId: string, name: string, config: Record<string, unknown>) => Promise<void>;
  onClose: () => void;
}

export const IntegrationConnectModal: React.FC<IntegrationConnectModalProps> = ({
  provider,
  onLoadRequirements,
  onConnect,
  onClose,
}) => {
  const [name, setName] = useState('');
  const [reqs, setReqs] = useState<WizardRequirements | null>(null);
  const [values, setValues] = useState<Record<string, unknown>>({});
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!provider) return;
    setName(`${provider.name} Connection`);
    setValues({});
    setError(null);
    setLoading(true);
    void onLoadRequirements(provider.providerId)
      .then((res) => {
        setReqs(res);
        const defaults: Record<string, unknown> = {};
        (res.configFields || []).forEach((f) => {
          if (f.defaultValue !== undefined) defaults[f.key] = f.defaultValue;
        });
        setValues(defaults);
      })
      .catch(() => setReqs(null))
      .finally(() => setLoading(false));
  }, [provider]);

  if (!provider) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    setSubmitting(true);
    setError(null);
    try {
      await onConnect(provider.providerId, name.trim(), values);
      onClose();
    } catch (err) {
      setError((err as { message?: string })?.message || 'Unable to connect integration.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-2xl max-h-[92vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
          <div>
            <h2 className="font-display text-lg font-semibold">Connect {provider.name}</h2>
            <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{provider.category} • {provider.authType || 'API'}</p>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>
            <X className="w-4 h-4" /> Close
          </button>
        </div>

        <form onSubmit={handleSubmit} className="flex-1 overflow-y-auto px-6 py-5 space-y-4">
          {loading && <CompanyStateBanner variant="loading" title="Loading Provider Requirements" />}
          {error && <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700">{error}</div>}
          {reqs?.instructions && (
            <div className="p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#18181B] text-xs">
              {reqs.instructions}
            </div>
          )}
          {reqs?.callbackUrl && (
            <div className="text-xs font-mono p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A]">
              Callback URL: {reqs.callbackUrl}
            </div>
          )}

          <div>
            <label htmlFor="int-name" className="block text-xs font-medium mb-1">Instance Name *</label>
            <input id="int-name" required value={name} onChange={(e) => setName(e.target.value)} className={companyRoleStyles.input} />
          </div>

          {(reqs?.configFields || []).map((f) => (
            <div key={f.key}>
              <label className="block text-xs font-medium mb-1">{f.label}{f.required && ' *'}</label>
              {f.fieldType === 'SELECT' ? (
                <select
                  required={f.required}
                  value={String(values[f.key] || '')}
                  onChange={(e) => setValues({ ...values, [f.key]: e.target.value })}
                  className={companyRoleStyles.input}
                >
                  <option value="">Select...</option>
                  {(f.options || []).map((opt) => <option key={opt} value={opt}>{opt}</option>)}
                </select>
              ) : f.fieldType === 'BOOLEAN' ? (
                <label className="flex items-center gap-2 text-xs">
                  <input type="checkbox" checked={Boolean(values[f.key])} onChange={(e) => setValues({ ...values, [f.key]: e.target.checked })} />
                  <span>{f.helpText || f.label}</span>
                </label>
              ) : (
                <input
                  type={f.fieldType === 'SECRET' ? 'password' : f.fieldType === 'INTEGER' ? 'number' : f.fieldType === 'URL' ? 'url' : 'text'}
                  required={f.required}
                  value={String(values[f.key] || '')}
                  onChange={(e) => setValues({ ...values, [f.key]: e.target.value })}
                  placeholder={f.placeholder || ''}
                  className={companyRoleStyles.input}
                />
              )}
              {f.helpText && f.fieldType !== 'BOOLEAN' && <p className="text-[11px] text-[#71717A] mt-1">{f.helpText}</p>}
            </div>
          ))}

          <div className="pt-4 border-t border-[#E4E4E7] dark:border-[#27272A] flex justify-between">
            <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>Close</button>
            <button type="submit" disabled={submitting} className={companyRoleStyles.primaryBtn}>
              <Plug className="w-4 h-4" /> {submitting ? 'Connecting...' : 'Connect Integration'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
