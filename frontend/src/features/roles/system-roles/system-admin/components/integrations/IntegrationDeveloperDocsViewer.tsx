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
                ? 'bg-primary text-primary-foreground'
                : 'bg-muted/40 text-muted-foreground hover:bg-muted'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {loading ? (
        <div className="p-8 text-center text-muted-foreground animate-pulse">Loading documentation topic...</div>
      ) : (
        <div className="rounded-xl border border-border/40 bg-card/60 p-6 space-y-6">
          <div>
            <h3 className="text-lg font-semibold text-foreground">{apiDoc?.title ?? 'Platform API Specifications'}</h3>
            <p className="text-xs text-muted-foreground mt-1">{apiDoc?.subtitle ?? 'OpenAPI 3.1 & JSON:API conforming endpoints'}</p>
          </div>

          <div className="p-3.5 rounded-lg bg-primary/10 border border-primary/20 text-xs text-primary-foreground">
            <span className="font-semibold text-primary">{apiDoc?.calloutTitle ?? 'Enterprise Security Note'}: </span>
            <span className="text-muted-foreground">{apiDoc?.calloutMessage ?? 'All requests must supply bearer token and HMAC-SHA256 signature.'}</span>
          </div>

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-foreground flex items-center gap-1.5">
                <Terminal className="w-3.5 h-3.5 text-primary" />
                cURL Request Example
              </span>
              <button
                onClick={() => handleCopy(apiDoc?.curlExample ?? 'curl -X GET https://api.hyrrapp.com/api/v1/integrations')}
                className="text-[11px] text-muted-foreground hover:text-foreground inline-flex items-center gap-1"
              >
                {copied ? <Check className="w-3 h-3 text-emerald-500" /> : <Copy className="w-3 h-3" />}
                {copied ? 'Copied' : 'Copy'}
              </button>
            </div>
            <pre className="p-3.5 rounded-lg bg-muted/40 border border-border/40 font-mono text-[11px] text-foreground overflow-x-auto">
              {apiDoc?.curlExample ?? `curl -X GET "https://api.hyrrapp.com/api/v1/integrations" \\\n  -H "Authorization: Bearer <TOKEN>" \\\n  -H "Accept: application/json"`}
            </pre>
          </div>

          <div className="space-y-2">
            <span className="text-xs font-semibold text-foreground flex items-center gap-1.5">
              <FileCode className="w-3.5 h-3.5 text-primary" />
              Standard JSON:API Response Envelope
            </span>
            <pre className="p-3.5 rounded-lg bg-muted/40 border border-border/40 font-mono text-[11px] text-foreground overflow-x-auto">
              {apiDoc?.jsonExample ?? `{\n  "status": "SUCCESS",\n  "message": "Resource retrieved",\n  "data": { ... }\n}`}
            </pre>
          </div>
        </div>
      )}
    </div>
  );
};
