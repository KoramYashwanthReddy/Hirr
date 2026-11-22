import React, { useState } from 'react';
import { Database, Mail, Key, ShieldCheck, Play, RefreshCw } from 'lucide-react';
import { ApiIntegrationsOverviewData, IntegrationCardData } from '../../types/system-admin-integrations.types';

interface Props {
  overview: ApiIntegrationsOverviewData | null;
  onTestDb: () => Promise<unknown>;
  onSendEmail: (email: string) => Promise<unknown>;
  onToggleGoogle: (disconnect: boolean) => Promise<unknown>;
  onRegenKey: () => Promise<unknown>;
}

export const IntegrationServicesGrid: React.FC<Props> = ({
  overview,
  onTestDb,
  onSendEmail,
  onToggleGoogle,
  onRegenKey,
}) => {
  const [acting, setActing] = useState<string | null>(null);
  const [emailInput, setEmailInput] = useState('');

  const handleAction = async (key: string, fn: () => Promise<unknown>) => {
    setActing(key);
    try {
      await fn();
    } finally {
      setActing(null);
    }
  };

  const services: Array<{ key: string; name: string; card?: IntegrationCardData; icon: React.ElementType; actionLabel: string; onAction: () => Promise<unknown> }> = [
    {
      key: 'google',
      name: 'Google OAuth 2.0',
      card: overview?.googleOAuth,
      icon: ShieldCheck,
      actionLabel: overview?.googleOAuth?.status === 'Connected' ? 'Disconnect' : 'Connect',
      onAction: () => onToggleGoogle(overview?.googleOAuth?.status === 'Connected'),
    },
    {
      key: 'database',
      name: 'PostgreSQL Relational DB',
      card: overview?.database,
      icon: Database,
      actionLabel: 'Test Connection',
      onAction: onTestDb,
    },
    {
      key: 'smtp',
      name: 'SMTP Email Delivery',
      card: overview?.smtp,
      icon: Mail,
      actionLabel: 'Send Probe Email',
      onAction: () => onSendEmail(emailInput || 'probe@hyrrapp.com'),
    },
    {
      key: 'restApi',
      name: 'Platform REST API v1',
      card: overview?.restApi,
      icon: Key,
      actionLabel: 'Regenerate API Key',
      onAction: onRegenKey,
    },
  ];

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
      {services.map(s => {
        const Icon = s.icon;
        const isConnected = s.card?.status === 'Connected' || s.card?.status === 'Operational';
        return (
          <div key={s.key} className="p-5 rounded-xl border border-border/40 bg-card/60 flex flex-col justify-between">
            <div>
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-3">
                  <div className="p-2.5 rounded-lg bg-primary/10 text-primary">
                    <Icon className="w-5 h-5" />
                  </div>
                  <div>
                    <h4 className="text-sm font-semibold text-foreground">{s.name}</h4>
                    <p className="text-xs text-muted-foreground">{s.card?.subtitle ?? s.card?.description ?? 'Platform service endpoint'}</p>
                  </div>
                </div>
                <span className={`text-[11px] font-semibold px-2 py-0.5 rounded-full border ${
                  isConnected ? 'bg-emerald-500/10 text-emerald-500 border-emerald-500/20' : 'bg-amber-500/10 text-amber-500 border-amber-500/20'
                }`}>
                  {s.card?.status ?? 'Connected'}
                </span>
              </div>

              <div className="mt-4 p-3 rounded-lg bg-muted/30 border border-border/30 text-xs font-mono space-y-1 text-muted-foreground">
                <div className="flex justify-between"><span>Endpoint:</span> <span className="text-foreground truncate max-w-[220px]">{s.card?.connectionUrl ?? s.card?.baseUrl ?? s.card?.redirectUri ?? 'Internal Managed'}</span></div>
                <div className="flex justify-between"><span>Speed / SLA:</span> <span className="text-emerald-500 font-semibold">{s.card?.connectionSpeed ?? 'Ultra Fast (<5ms)'}</span></div>
                <div className="flex justify-between"><span>Verified:</span> <span>{s.card?.lastVerified ?? 'Real-time telemetry'}</span></div>
              </div>
            </div>

            <div className="mt-4 pt-3 border-t border-border/30 flex items-center justify-between gap-2">
              {s.key === 'smtp' && (
                <input
                  type="email"
                  value={emailInput}
                  onChange={e => setEmailInput(e.target.value)}
                  placeholder="test@domain.com"
                  className="px-2.5 py-1 text-xs rounded border border-border/50 bg-background/50 text-foreground flex-1"
                />
              )}
              <button
                onClick={() => handleAction(s.key, s.onAction)}
                disabled={acting === s.key}
                className="ml-auto inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-lg bg-secondary text-secondary-foreground hover:bg-secondary/80 border border-border/40 transition disabled:opacity-50"
              >
                {acting === s.key ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
                {s.actionLabel}
              </button>
            </div>
          </div>
        );
      })}
    </div>
  );
};
