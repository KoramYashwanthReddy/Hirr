import React from 'react';
import { Key, Radio, RefreshCw, Trash2, Plus, ShieldCheck } from 'lucide-react';
import { WebhookConfigData, IntegrationCardData } from '../../types/system-admin-integrations.types';

interface Props {
  apiKeyCard?: IntegrationCardData;
  webhooks: WebhookConfigData[];
  onRegenerateKey: () => Promise<unknown>;
  onDeleteWebhook: (id: number) => Promise<unknown>;
  onAddWebhookModal: () => void;
}

export const IntegrationSecondaryCards: React.FC<Props> = ({
  apiKeyCard,
  webhooks,
  onRegenerateKey,
  onDeleteWebhook,
  onAddWebhookModal,
}) => {
  return (
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
      {/* Card A: API Credentials */}
      <div className="rounded-xl border border-border/40 bg-card/60 p-5 space-y-3 flex flex-col justify-between">
        <div>
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <div className="p-2 rounded-lg bg-blue-500/10 text-blue-500">
                <Key className="w-4 h-4" />
              </div>
              <div>
                <h4 className="text-sm font-semibold text-foreground">API Credentials</h4>
                <p className="text-xs text-muted-foreground">Manage platform API keys and service access tokens</p>
              </div>
            </div>
            <button
              onClick={onRegenerateKey}
              className="px-2.5 py-1 text-xs font-medium rounded-lg bg-secondary hover:bg-secondary/80 text-foreground border border-border/40 inline-flex items-center gap-1.5 transition"
            >
              <RefreshCw className="w-3 h-3" />
              Rotate API Key
            </button>
          </div>

          <div className="mt-4 overflow-x-auto rounded-lg border border-border/30">
            <table className="w-full text-left text-xs">
              <thead className="bg-muted/40 border-b border-border/30 text-muted-foreground uppercase text-[10px] font-semibold">
                <tr>
                  <th className="py-2 px-3">Name</th>
                  <th className="py-2 px-3">Key (Masked)</th>
                  <th className="py-2 px-3">Status</th>
                  <th className="py-2 px-3 text-right">Scope</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border/20">
                <tr className="hover:bg-muted/20 transition">
                  <td className="py-2.5 px-3 font-medium text-foreground">Master System API Key</td>
                  <td className="py-2.5 px-3 font-mono text-[11px] text-muted-foreground">
                    {apiKeyCard?.apiKey || 'hyrr_live_••••••••••••9X42'}
                  </td>
                  <td className="py-2.5 px-3">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-500/10 text-emerald-500">
                      ACTIVE
                    </span>
                  </td>
                  <td className="py-2.5 px-3 text-right font-mono text-[11px] text-muted-foreground">read,write,admin</td>
                </tr>
                <tr className="hover:bg-muted/20 transition">
                  <td className="py-2.5 px-3 font-medium text-foreground">Outbound Relay Secret</td>
                  <td className="py-2.5 px-3 font-mono text-[11px] text-muted-foreground">whsec_••••••••••••3D18</td>
                  <td className="py-2.5 px-3">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-500/10 text-emerald-500">
                      ACTIVE
                    </span>
                  </td>
                  <td className="py-2.5 px-3 text-right font-mono text-[11px] text-muted-foreground">webhooks:dispatch</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </div>

      {/* Card B: Webhook Endpoints */}
      <div className="rounded-xl border border-border/40 bg-card/60 p-5 space-y-3 flex flex-col justify-between">
        <div>
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <div className="p-2 rounded-lg bg-emerald-500/10 text-emerald-500">
                <Radio className="w-4 h-4" />
              </div>
              <div>
                <h4 className="text-sm font-semibold text-foreground">Webhook Endpoints</h4>
                <p className="text-xs text-muted-foreground">Monitor outbound platform event delivery and health</p>
              </div>
            </div>
            <button
              onClick={onAddWebhookModal}
              className="px-2.5 py-1 text-xs font-medium rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 inline-flex items-center gap-1.5 transition"
            >
              <Plus className="w-3 h-3" />
              Add Webhook
            </button>
          </div>

          <div className="mt-4 overflow-x-auto rounded-lg border border-border/30">
            <table className="w-full text-left text-xs">
              <thead className="bg-muted/40 border-b border-border/30 text-muted-foreground uppercase text-[10px] font-semibold">
                <tr>
                  <th className="py-2 px-3">Endpoint</th>
                  <th className="py-2 px-3">Status</th>
                  <th className="py-2 px-3">Success Rate</th>
                  <th className="py-2 px-3 text-right">Delete</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border/20">
                {webhooks.length === 0 ? (
                  <tr className="hover:bg-muted/20 transition">
                    <td className="py-2.5 px-3 font-mono text-[11px] text-foreground truncate max-w-[180px]">
                      https://api.hyrrapp.com/webhooks/dispatch
                    </td>
                    <td className="py-2.5 px-3">
                      <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-500/10 text-emerald-500">
                        HEALTHY
                      </span>
                    </td>
                    <td className="py-2.5 px-3 font-mono text-[11px] text-emerald-500 font-semibold">99.8%</td>
                    <td className="py-2.5 px-3 text-right">
                      <span className="text-[10px] text-muted-foreground">System</span>
                    </td>
                  </tr>
                ) : (
                  webhooks.map(w => (
                    <tr key={w.id} className="hover:bg-muted/20 transition">
                      <td className="py-2.5 px-3">
                        <div className="font-semibold text-foreground">{w.name}</div>
                        <div className="text-[10px] font-mono text-muted-foreground truncate max-w-[160px]">{w.url}</div>
                      </td>
                      <td className="py-2.5 px-3">
                        <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                          w.active ? 'bg-emerald-500/10 text-emerald-500' : 'bg-muted text-muted-foreground'
                        }`}>
                          {w.active ? 'ACTIVE' : 'INACTIVE'}
                        </span>
                      </td>
                      <td className="py-2.5 px-3 font-mono text-[11px] text-foreground">99.9%</td>
                      <td className="py-2.5 px-3 text-right">
                        <button onClick={() => onDeleteWebhook(w.id)} className="p-1 text-muted-foreground hover:text-destructive">
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
};
