import React from 'react';
import { ShieldCheck, Database, Mail, Code2, Play, Link2, CheckCircle2, AlertCircle, Clock } from 'lucide-react';
import { IntegrationCardData } from '../../types/system-admin-integrations.types';

interface Props {
  googleOAuth?: IntegrationCardData | null;
  database?: IntegrationCardData | null;
  smtp?: IntegrationCardData | null;
  restApi?: IntegrationCardData | null;
  loading: boolean;
  onTest: (key: string) => Promise<void>;
}

function statusBadge(status?: string) {
  const s = (status ?? '').toUpperCase();
  if (s === 'CONNECTED' || s === 'ACTIVE' || s === 'OPERATIONAL')
    return <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-500/15 text-emerald-400 tracking-wide">CONNECTED</span>;
  if (s === 'ACTIVE')
    return <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-blue-500/15 text-blue-400 tracking-wide">ACTIVE</span>;
  if (s === 'DEGRADED' || s === 'WARNING')
    return <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-500/15 text-amber-400 tracking-wide">DEGRADED</span>;
  return <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-muted text-muted-foreground tracking-wide">{status ?? 'UNKNOWN'}</span>;
}

function activeBadge(status?: string) {
  const s = (status ?? '').toUpperCase();
  if (s === 'ACTIVE' || s === 'CONNECTED' || s === 'OPERATIONAL')
    return <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-blue-500/15 text-blue-400 tracking-wide">ACTIVE</span>;
  return <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-muted text-muted-foreground tracking-wide">{status ?? '—'}</span>;
}

interface CardProps {
  icon: React.ReactNode;
  name: string;
  subtitle: string;
  status: string | undefined;
  badgeType: 'connected' | 'active';
  endpoint: string;
  speed: string;
  verified: string;
  actionLabel: string;
  actionIcon: React.ReactNode;
  onAction: () => void;
}

const IntegrationCard: React.FC<CardProps> = ({
  icon, name, subtitle, status, badgeType,
  endpoint, speed, verified, actionLabel, actionIcon, onAction,
}) => (
  <div className="rounded-xl border border-border/40 bg-card/60 backdrop-blur-sm flex flex-col overflow-hidden">
    <div className="flex items-center justify-between px-5 py-4 border-b border-border/30">
      <div className="flex items-center gap-3">
        <div className="p-2 rounded-lg bg-muted/50 text-foreground">{icon}</div>
        <div>
          <div className="text-sm font-semibold text-foreground font-space-grotesk">{name}</div>
          <div className="text-xs text-muted-foreground mt-0.5">{subtitle}</div>
        </div>
      </div>
      {badgeType === 'active' ? activeBadge(status) : statusBadge(status)}
    </div>
    <div className="px-5 py-4 flex flex-col gap-2.5 flex-1">
      <div className="flex items-start justify-between text-xs">
        <span className="text-muted-foreground font-medium w-20 shrink-0">Endpoint:</span>
        <span className="text-foreground font-mono truncate max-w-[260px] text-right" title={endpoint}>{endpoint}</span>
      </div>
      <div className="flex items-start justify-between text-xs">
        <span className="text-muted-foreground font-medium w-20 shrink-0">Speed / SLA:</span>
        <span className="text-emerald-400 font-semibold">{speed}</span>
      </div>
      <div className="flex items-start justify-between text-xs">
        <span className="text-muted-foreground font-medium w-20 shrink-0">Verified:</span>
        <span className="text-muted-foreground">{verified}</span>
      </div>
    </div>
    <div className="px-5 pb-4">
      <button
        onClick={onAction}
        className="w-full flex items-center justify-center gap-2 py-2 text-xs font-medium rounded-lg border border-border/40 bg-background/60 hover:bg-muted text-foreground transition-colors"
      >
        {actionIcon}
        {actionLabel}
      </button>
    </div>
  </div>
);

function fmt(d?: string) {
  if (!d) return '—';
  try { return new Date(d).toLocaleString('en-US', { month: 'short', day: 'numeric', year: 'numeric', hour: 'numeric', minute: '2-digit', hour12: true }); }
  catch { return d; }
}

export const IntegrationServiceCards: React.FC<Props> = ({ googleOAuth, database, smtp, restApi, loading, onTest }) => {
  if (loading) {
    return (
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {[0, 1, 2, 3].map(i => (
          <div key={i} className="rounded-xl border border-border/40 bg-card/60 h-44 animate-pulse" />
        ))}
      </div>
    );
  }

  const cards: CardProps[] = [
    {
      icon: <ShieldCheck className="w-4 h-4" />,
      name: googleOAuth?.name ?? 'Google OAuth 2.0',
      subtitle: googleOAuth?.subtitle ?? 'Social authentication provider',
      status: googleOAuth?.status,
      badgeType: 'connected',
      endpoint: googleOAuth?.redirectUri ?? googleOAuth?.baseUrl ?? 'http://localhost:8080/oauth/callback',
      speed: googleOAuth?.connectionSpeed ?? 'Ultra Fast (<5ms)',
      verified: fmt(googleOAuth?.lastVerified),
      actionLabel: 'Connect',
      actionIcon: <Link2 className="w-3.5 h-3.5" />,
      onAction: () => onTest('google-oauth'),
    },
    {
      icon: <Database className="w-4 h-4" />,
      name: database?.name ?? 'PostgreSQL Relational DB',
      subtitle: database?.subtitle ?? 'Main relational database cluster',
      status: database?.status ?? 'ACTIVE',
      badgeType: 'active',
      endpoint: database?.connectionUrl ?? `postgresql://postgres:*******@loca...`,
      speed: database?.connectionSpeed ?? 'Ultra Fast (<5ms)',
      verified: fmt(database?.lastVerified),
      actionLabel: 'Test Connection',
      actionIcon: <Play className="w-3.5 h-3.5" />,
      onAction: () => onTest('database'),
    },
    {
      icon: <Mail className="w-4 h-4" />,
      name: smtp?.name ?? 'SMTP Email Delivery',
      subtitle: smtp?.subtitle ?? 'Transactional email delivery service',
      status: smtp?.status,
      badgeType: 'connected',
      endpoint: smtp?.smtpHost ? `${smtp.smtpHost}:${smtp.smtpPort ?? 587}` : 'Internal Managed',
      speed: smtp?.connectionSpeed ?? 'Ultra Fast (<5ms)',
      verified: fmt(smtp?.lastVerified),
      actionLabel: 'Send Probe Email',
      actionIcon: <CheckCircle2 className="w-3.5 h-3.5" />,
      onAction: () => onTest('smtp'),
    },
    {
      icon: <Code2 className="w-4 h-4" />,
      name: restApi?.name ?? 'Platform REST API v1',
      subtitle: restApi?.subtitle ?? 'Public developer API endpoints',
      status: restApi?.status ?? 'ACTIVE',
      badgeType: 'active',
      endpoint: restApi?.baseUrl ?? 'http://localhost:8080/api/v1',
      speed: restApi?.connectionSpeed ?? 'Ultra Fast (<5ms)',
      verified: fmt(restApi?.lastVerified) !== '—' ? fmt(restApi?.lastVerified) : 'Real-time telemetry',
      actionLabel: 'Regenerate API Key',
      actionIcon: <AlertCircle className="w-3.5 h-3.5" />,
      onAction: () => onTest('rest-api'),
    },
  ];

  return (
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
      {cards.map(card => <IntegrationCard key={card.name} {...card} />)}
    </div>
  );
};
