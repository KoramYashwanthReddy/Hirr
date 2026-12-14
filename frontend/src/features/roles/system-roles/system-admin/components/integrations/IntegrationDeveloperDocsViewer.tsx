import React, { useState } from 'react';
import { ApiDocumentation } from '../../types/system-admin-integrations.types';
import { BookOpen, Copy, Check, Terminal, FileCode } from 'lucide-react';

interface Props {
  apiDoc: ApiDocumentation | null;
  activeTopic: string;
  onSelectTopic: (t: string) => void;
  loading: boolean;
}

export const IntegrationDeveloperDocsViewer: React.FC<Props> = ({
  apiDoc,
  activeTopic,
  onSelectTopic,
  loading,
}) => {
  const [copied, setCopied] = useState(false);

  const topics = [
    { key: 'overview', label: 'Platform API Overview' },
    { key: 'authentication', label: 'Authentication & Tokens' },
    { key: 'webhooks', label: 'Webhook Specifications' },
    { key: 'ats', label: 'ATS Connectors' },
    { key: 'messaging', label: 'Email & Messaging Delivery' },
  ];

  const handleCopy = (text: string) => {
    navigator.clipboard.writeText(text);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  return (
    <div className="space-y-6">
      {/* Topic selection bar */}
      <div className="flex items-center gap-2 overflow-x-auto pb-1">
        {topics.map(t => (
          <button
            key={t.key}
            onClick={() => onSelectTopic(t.key)}
            className={`px-3.5 py-1.5 rounded-lg text-xs font-medium transition whitespace-nowrap ${
              activeTopic === t.key
                ? 'bg-blue-600 text-white'
                : 'bg-slate-100/40 text-slate-500 hover:bg-slate-50'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {loading ? (
        <div className="p-8 text-center text-slate-500 animate-pulse">Loading documentation topic...</div>
      ) : !apiDoc ? (
        <div className="rounded-xl border border-dashed border-slate-200 bg-white p-8 text-center text-xs text-slate-500">
          No specification document returned for this topic.
        </div>
      ) : (
        <div className="rounded-xl border border-slate-200 bg-white p-6 space-y-6">
          <div>
            <h3 className="text-lg font-semibold text-slate-900">{apiDoc.title}</h3>
            {apiDoc.subtitle && <p className="text-xs text-slate-500 mt-1">{apiDoc.subtitle}</p>}
          </div>

          {apiDoc.calloutMessage && (
            <div className="p-3.5 rounded-lg bg-blue-50 border border-blue-200 text-xs">
              <span className="font-semibold text-blue-700">{apiDoc.calloutTitle || 'Note'}: </span>
              <span className="text-slate-600">{apiDoc.calloutMessage}</span>
            </div>
          )}

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-slate-900 flex items-center gap-1.5">
                <Terminal className="w-3.5 h-3.5 text-blue-600" />
                cURL Request Example
              </span>
              <button
                type="button"
                onClick={() => handleCopy(apiDoc.curlExample)}
                className="text-[11px] text-slate-500 hover:text-slate-900 inline-flex items-center gap-1 cursor-pointer"
              >
                {copied ? <Check className="w-3 h-3 text-emerald-500" /> : <Copy className="w-3 h-3" />}
                {copied ? 'Copied' : 'Copy'}
              </button>
            </div>
            <pre className="p-3.5 rounded-lg bg-slate-100/40 border border-slate-200 font-mono text-[11px] text-slate-900 overflow-x-auto">
              {apiDoc.curlExample}
            </pre>
          </div>

          <div className="space-y-2">
            <span className="text-xs font-semibold text-slate-900 flex items-center gap-1.5">
              <FileCode className="w-3.5 h-3.5 text-blue-600" />
              Standard Response Envelope
            </span>
            <pre className="p-3.5 rounded-lg bg-slate-100/40 border border-slate-200 font-mono text-[11px] text-slate-900 overflow-x-auto">
              {apiDoc.jsonExample}
            </pre>
          </div>
        </div>
      )}
    </div>
  );
};
