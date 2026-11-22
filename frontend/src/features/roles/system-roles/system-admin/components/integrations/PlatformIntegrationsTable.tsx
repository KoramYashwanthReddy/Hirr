import React, { useState, useMemo } from 'react';
import { Plug, CheckCircle2, AlertTriangle, XCircle, Sliders, Play, RefreshCw } from 'lucide-react';
import { ApiIntegrationsOverviewData } from '../../types/system-admin-integrations.types';
import { PlatformIntegrationsFilters } from './PlatformIntegrationsFilters';

export interface PlatformIntegrationRow {
  id: string;
  name: string;
  category: string;
  status: 'Connected' | 'Configuration Required' | 'Disconnected' | 'Degraded';
  env: 'Production' | 'Staging';
  lastSync: string;
  health: number;
  updated: string;
  provider: string;
  desc: string;
  endpoint?: string;
  speed?: string;
}

interface Props {
  overview: ApiIntegrationsOverviewData | null;
  onTest: (key: string) => Promise<unknown>;
  onConfigure: (item: PlatformIntegrationRow) => void;
  loading: boolean;
}

export const PlatformIntegrationsTable: React.FC<Props> = ({ overview, onTest, onConfigure, loading }) => {
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('ALL');
  const [status, setStatus] = useState('ALL');
  const [env, setEnv] = useState('ALL');
  const [testingKey, setTestingKey] = useState<string | null>(null);

  const items: PlatformIntegrationRow[] = useMemo(() => [
    {
      id: 'google-oauth', name: 'Google OAuth 2.0', category: 'Authentication',
      status: (overview?.googleOAuth?.status as any) || 'Connected', env: 'Production',
      lastSync: '2 minutes ago', health: 99.99, updated: overview?.googleOAuth?.lastVerified || '22/09/2026',
      provider: 'Google', desc: 'Authentication provider for user login and Google OAuth.',
      endpoint: overview?.googleOAuth?.redirectUri || 'http://localhost:8080/auth/oauth/callback',
    },
    {
      id: 'database', name: 'PostgreSQL Relational DB', category: 'Database',
      status: (overview?.database?.status as any) || 'Connected', env: 'Production',
      lastSync: '30 seconds ago', health: 99.95, updated: overview?.database?.lastVerified || '22/09/2026',
      provider: 'PostgreSQL', desc: 'Primary relational database for storage and data persistence.',
      endpoint: overview?.database?.connectionUrl || 'postgres://localhost:5432/hyrr_prod',
    },
    {
      id: 'smtp', name: 'SMTP Email Delivery', category: 'Email & Messaging',
      status: (overview?.smtp?.status as any) || 'Connected', env: 'Production',
      lastSync: '5 minutes ago', health: 99.92, updated: overview?.smtp?.lastVerified || '21/09/2026',
      provider: 'SendGrid', desc: 'Transactional and alert notification delivery gateway service.',
      endpoint: overview?.smtp?.smtpHost || 'smtp.internal.hyrrapp.com:587',
    },
    {
      id: 'rest-api', name: 'Platform REST API v1', category: 'API & Developer',
      status: (overview?.restApi?.status as any) || 'Connected', env: 'Production',
      lastSync: 'Just now', health: 99.98, updated: '22/09/2026',
      provider: 'Hyrr Core', desc: 'Public and developer REST v1 endpoints and key governance.',
      endpoint: overview?.restApi?.baseUrl || 'http://localhost:8080/api/v1',
    },
    {
      id: 'calendar', name: 'Google Calendar API', category: 'Calendar',
      status: 'Configuration Required', env: 'Production',
      lastSync: '-', health: 82.4, updated: '20/09/2026',
      provider: 'Google', desc: 'Calendar sync for automated interview scheduling and invites.',
      endpoint: 'https://api.hyrrapp.com/auth/calendar/callback',
    },
    {
      id: 'storage', name: 'Cloud Storage (AWS S3)', category: 'Storage',
      status: 'Disconnected', env: 'Staging',
      lastSync: '-', health: 0, updated: '18/09/2026',
      provider: 'AWS', desc: 'Object storage for resumes, candidate attachments, and documents.',
      endpoint: 's3://hyrr-staging-uploads',
    },
    {
      id: 'stripe', name: 'Stripe Payments', category: 'Payments',
      status: 'Connected', env: 'Production',
      lastSync: '10 minutes ago', health: 99.98, updated: '18/09/2026',
      provider: 'Stripe', desc: 'Billing provider for tenant subscriptions and invoicing.',
      endpoint: 'https://api.hyrrapp.com/webhooks/stripe',
    },
    {
      id: 'openai', name: 'OpenAI LLM Gateway', category: 'AI Services',
      status: 'Connected', env: 'Production',
      lastSync: '15 minutes ago', health: 99.9, updated: '17/09/2026',
      provider: 'OpenAI', desc: 'AI LLM service for resume parsing and candidate matching.',
      endpoint: 'https://api.openai.com/v1',
    },
  ], [overview]);

  const filtered = useMemo(() => items.filter(i => {
    if (search && !i.name.toLowerCase().includes(search.toLowerCase()) && !i.category.toLowerCase().includes(search.toLowerCase())) return false;
    if (category !== 'ALL' && i.category !== category) return false;
    if (status !== 'ALL' && i.status !== status) return false;
    if (env !== 'ALL' && i.env !== env) return false;
    return true;
  }), [items, search, category, status, env]);

  const handleTest = async (id: string) => {
    setTestingKey(id);
    try { await onTest(id); } finally { setTestingKey(null); }
  };

  return (
    <div className="rounded-xl border border-border/40 bg-card/60 p-5 space-y-4">
      <PlatformIntegrationsFilters
        search={search} onSearchChange={setSearch}
        category={category} onCategoryChange={setCategory}
        status={status} onStatusChange={setStatus}
        env={env} onEnvChange={setEnv}
        onReset={() => { setSearch(''); setCategory('ALL'); setStatus('ALL'); setEnv('ALL'); }}
      />

      <div className="flex items-center justify-between pt-1">
        <div className="flex items-center gap-2">
          <h3 className="text-sm font-semibold text-foreground">Platform Integrations</h3>
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-primary/10 text-primary">{filtered.length} Total</span>
        </div>
        <span className="text-[11px] text-muted-foreground">Click <strong>Configure</strong> or <strong>Test</strong> on any row</span>
      </div>

      <div className="overflow-x-auto rounded-lg border border-border/30">
        <table className="w-full text-left text-xs">
          <thead className="bg-muted/40 border-b border-border/30 text-muted-foreground uppercase text-[10px] font-semibold tracking-wider">
            <tr>
              <th className="py-2.5 px-3">Integration</th>
              <th className="py-2.5 px-3">Category</th>
              <th className="py-2.5 px-3">Status</th>
              <th className="py-2.5 px-3">Environment</th>
              <th className="py-2.5 px-3">Last Sync</th>
              <th className="py-2.5 px-3">Health SLA</th>
              <th className="py-2.5 px-3">Updated</th>
              <th className="py-2.5 px-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border/20">
            {loading ? (
              <tr><td colSpan={8} className="py-8 text-center text-muted-foreground animate-pulse">Loading platform integrations...</td></tr>
            ) : filtered.length === 0 ? (
              <tr><td colSpan={8} className="py-8 text-center text-muted-foreground">No integrations matching filters.</td></tr>
            ) : (
              filtered.map(item => {
                const isConn = item.status === 'Connected';
                const isWarn = item.status === 'Configuration Required' || item.status === 'Degraded';
                return (
                  <tr key={item.id} className="hover:bg-muted/20 transition">
                    <td className="py-3 px-3">
                      <div className="flex items-center gap-2.5">
                        <div className="p-1.5 rounded-lg bg-primary/10 text-primary"><Plug className="w-3.5 h-3.5" /></div>
                        <div>
                          <div className="font-semibold text-foreground">{item.name}</div>
                          <div className="text-[11px] text-muted-foreground truncate max-w-[200px]">{item.desc}</div>
                        </div>
                      </div>
                    </td>
                    <td className="py-3 px-3">
                      <span className="px-2 py-0.5 rounded text-[10px] font-medium bg-muted text-foreground border border-border/30">{item.category}</span>
                    </td>
                    <td className="py-3 px-3">
                      <span className={`inline-flex items-center gap-1 text-[10px] font-semibold px-2 py-0.5 rounded-full ${
                        isConn ? 'bg-emerald-500/10 text-emerald-500 border border-emerald-500/20' : isWarn ? 'bg-amber-500/10 text-amber-500 border border-amber-500/20' : 'bg-destructive/10 text-destructive border border-destructive/20'
                      }`}>
                        {isConn ? <CheckCircle2 className="w-3 h-3" /> : isWarn ? <AlertTriangle className="w-3 h-3" /> : <XCircle className="w-3 h-3" />}
                        {item.status}
                      </span>
                    </td>
                    <td className="py-3 px-3 text-[11px] font-mono text-muted-foreground">{item.env}</td>
                    <td className="py-3 px-3 text-muted-foreground text-[11px]">{item.lastSync}</td>
                    <td className="py-3 px-3">
                      <div className="flex items-center gap-2">
                        <div className="w-16 h-1.5 rounded-full bg-muted overflow-hidden">
                          <div className={`h-full rounded-full ${item.health > 90 ? 'bg-emerald-500' : item.health > 50 ? 'bg-amber-500' : 'bg-destructive'}`} style={{ width: `${item.health}%` }} />
                        </div>
                        <span className="font-mono text-[11px] text-foreground">{item.health}%</span>
                      </div>
                    </td>
                    <td className="py-3 px-3 text-muted-foreground text-[11px]">{item.updated}</td>
                    <td className="py-3 px-3 text-right space-x-1.5 whitespace-nowrap">
                      <button onClick={() => handleTest(item.id)} disabled={testingKey === item.id} className="px-2 py-1 text-[11px] rounded bg-secondary hover:bg-secondary/80 text-foreground border border-border/40 inline-flex items-center gap-1 disabled:opacity-50">
                        {testingKey === item.id ? <RefreshCw className="w-3 h-3 animate-spin" /> : <Play className="w-3 h-3" />} Test
                      </button>
                      <button onClick={() => onConfigure(item)} className="px-2 py-1 text-[11px] rounded bg-primary/10 hover:bg-primary/20 text-primary border border-primary/20 inline-flex items-center gap-1">
                        <Sliders className="w-3 h-3" /> Configure
                      </button>
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};
