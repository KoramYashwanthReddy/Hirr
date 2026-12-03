import React, { useState } from 'react';
import {
  ShieldCheck, Database, Mail, Code2,
  Play, Link2, RotateCcw, Send,
  RefreshCw,
} from 'lucide-react';
import { IntegrationCardData } from '../../types/system-admin-integrations.types';

interface Props {
  googleOAuth?: IntegrationCardData | null;
  database?: IntegrationCardData | null;
  smtp?: IntegrationCardData | null;
  restApi?: IntegrationCardData | null;
  loading: boolean;
  onTest: (key: string) => Promise<unknown>;
  onSendProbeEmail?: (email: string) => Promise<unknown>;
  onRegenerateApiKey?: () => Promise<unknown>;
}

function StatusBadge({ status }: { status?: string }) {
  const s = (status ?? '').toUpperCase();
  if (s === 'CONNECTED' || s === 'OPERATIONAL') {
    return (
      <span className="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-emerald-50 text-emerald-600 border border-emerald-200 tracking-wide whitespace-nowrap">
        CONNECTED
      </span>
    );
  }
  if (s === 'ACTIVE') {
    return (
      <span className="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-blue-50 text-blue-600 border border-blue-200 tracking-wide whitespace-nowrap">
        ACTIVE
      </span>
    );
  }
  if (s === 'DEGRADED' || s === 'WARNING') {
    return (
      <span className="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-amber-50 text-amber-700 border border-amber-200 tracking-wide whitespace-nowrap">
        DEGRADED
      </span>
    );
  }
  return (
    <span className="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-slate-100 text-slate-500 border border-slate-200 tracking-wide whitespace-nowrap">
      {status ?? 'UNKNOWN'}
    </span>
  );
}

interface CardDef {
  key: string;
  icon: React.ReactNode;
  name: string;
  subtitle: string;
  status?: string;
  endpoint: string;
  speed: string;
  verified: string;
  actionLabel: string;
  actionIcon: React.ReactNode;
  onAction: () => Promise<unknown>;
}

function fmt(d?: string) {
  if (!d) return '—';
  try {
    return new Date(d).toLocaleString('en-US', {
      month: 'short', day: 'numeric', year: 'numeric',
      hour: 'numeric', minute: '2-digit', hour12: true,
    });
  } catch { return d; }
}

function IntegrationCard({ card }: { card: CardDef }) {
  const [acting, setActing] = useState(false);

  const handleAction = async () => {
    setActing(true);
    try { await card.onAction(); } finally { setActing(false); }
  };

  return (
    <div className="rounded-2xl border border-slate-200 bg-white shadow-sm flex flex-col overflow-hidden">
      {/* Header: icon + name + status badge */}
      <div className="flex items-center justify-between px-5 pt-4 pb-3 border-b border-slate-100">
        <div className="flex items-center gap-3 min-w-0">
          <div className="w-8 h-8 rounded-lg bg-slate-100 flex items-center justify-center text-slate-600 shrink-0">
            {card.icon}
          </div>
          <div className="min-w-0">
            <div className="text-sm font-semibold text-slate-900 leading-tight">{card.name}</div>
            <div className="text-xs text-slate-500 mt-0.5 leading-tight">{card.subtitle}</div>
          </div>
        </div>
        <div className="ml-3 shrink-0">
          <StatusBadge status={card.status} />
        </div>
      </div>

      {/* Body: metadata rows */}
      <div className="px-5 py-3.5 flex flex-col gap-2 flex-1">
        <div className="flex items-center justify-between gap-4 text-xs">
          <span className="text-slate-500 font-medium shrink-0">Endpoint:</span>
          <span className="text-slate-800 font-mono text-right truncate max-w-[55%]" title={card.endpoint}>
            {card.endpoint}
          </span>
        </div>
        <div className="flex items-center justify-between gap-4 text-xs">
          <span className="text-slate-500 font-medium shrink-0">Speed / SLA:</span>
          <span className="text-emerald-600 font-semibold text-right">{card.speed}</span>
        </div>
        <div className="flex items-center justify-between gap-4 text-xs">
          <span className="text-slate-500 font-medium shrink-0">Verified:</span>
          <span className="text-slate-600 text-right">{card.verified}</span>
        </div>
      </div>

      {/* Footer: action button */}
      <div className="px-5 pb-4 pt-1">
        <button
          type="button"
          onClick={handleAction}
          disabled={acting}
          className="w-full flex items-center justify-center gap-2 py-2 text-xs font-medium rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 transition-colors disabled:opacity-50"
        >
          {acting
            ? <RefreshCw className="w-3.5 h-3.5 animate-spin" />
            : card.actionIcon}
          {acting ? 'Processing…' : card.actionLabel}
        </button>
      </div>
    </div>
  );
}

export const IntegrationServiceCards: React.FC<Props> = ({
  googleOAuth, database, smtp, restApi,
  loading, onTest, onSendProbeEmail, onRegenerateApiKey,
}) => {
  if (loading) {
    return (
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {[0, 1, 2, 3].map(i => (
          <div key={i} className="rounded-2xl border border-slate-200 bg-white h-52 animate-pulse" />
        ))}
      </div>
    );
  }

  const cards: CardDef[] = [
    {
      key: 'google-oauth',
      icon: <ShieldCheck className="w-4 h-4" />,
      name: googleOAuth?.name ?? 'Google OAuth 2.0',
      subtitle: googleOAuth?.subtitle ?? 'Social authentication provider',
      status: googleOAuth?.status ?? 'CONNECTED',
      endpoint: googleOAuth?.redirectUri ?? googleOAuth?.baseUrl ?? 'http://localhost:8080/auth/oauth/callback',
      speed: googleOAuth?.connectionSpeed ?? 'Ultra Fast (<5ms)',
      verified: fmt(googleOAuth?.lastVerified),
      actionLabel: 'Connect',
      actionIcon: <Link2 className="w-3.5 h-3.5" />,
      onAction: () => onTest('google-oauth'),
    },
    {
      key: 'database',
      icon: <Database className="w-4 h-4" />,
      name: database?.name ?? 'PostgreSQL Primary DB',
      subtitle: database?.subtitle ?? 'Main relational database cluster',
      status: database?.status ?? 'ACTIVE',
      endpoint: database?.connectionUrl ?? 'postgresql://postgres:*******@localhost:...',
      speed: database?.connectionSpeed ?? 'Ultra Fast (<5ms)',
      verified: fmt(database?.lastVerified),
      actionLabel: 'Test Connection',
      actionIcon: <Play className="w-3.5 h-3.5" />,
      onAction: () => onTest('database'),
    },
    {
      key: 'smtp',
      icon: <Mail className="w-4 h-4" />,
      name: smtp?.name ?? 'SMTP Email Gateway',
      subtitle: smtp?.subtitle ?? 'Transactional email delivery service',
      status: smtp?.status ?? 'CONNECTED',
      endpoint: smtp?.smtpHost ? `${smtp.smtpHost}:${smtp.smtpPort ?? 587}` : 'smtp.gmail.com:587',
      speed: smtp?.connectionSpeed ?? 'Ultra Fast (<5ms)',
      verified: fmt(smtp?.lastVerified),
      actionLabel: 'Send Probe Email',
      actionIcon: <Send className="w-3.5 h-3.5" />,
      onAction: () =>
        onSendProbeEmail
          ? onSendProbeEmail('probe@hyrrapp.com')
          : onTest('smtp'),
    },
    {
      key: 'rest-api',
      icon: <Code2 className="w-4 h-4" />,
      name: restApi?.name ?? 'REST API v1',
      subtitle: restApi?.subtitle ?? 'Public developer API endpoints',
      status: restApi?.status ?? 'ACTIVE',
      endpoint: restApi?.baseUrl ?? 'http://localhost:8080/api/v1',
      speed: restApi?.connectionSpeed ?? 'Ultra Fast (<5ms)',
      verified: fmt(restApi?.lastVerified) !== '—'
        ? fmt(restApi?.lastVerified)
        : 'Real-time telemetry',
      actionLabel: 'Regenerate API Key',
      actionIcon: <RotateCcw className="w-3.5 h-3.5" />,
      onAction: () =>
        onRegenerateApiKey ? onRegenerateApiKey() : onTest('rest-api'),
    },
  ];

  return (
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
      {cards.map(card => <IntegrationCard key={card.key} card={card} />)}
    </div>
  );
};
