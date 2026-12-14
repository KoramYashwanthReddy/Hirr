import React from 'react';
import { InboundWebhookEvent, InboundWebhookStats, WebhookConfigData } from '../../types/system-admin-integrations.types';
import { Radio, RefreshCw, CheckCircle2, XCircle, Trash2, ShieldCheck, ShieldAlert } from 'lucide-react';

interface Props {
  stats: InboundWebhookStats | null;
  events: InboundWebhookEvent[];
  outboundWebhooks: WebhookConfigData[];
  onReplay: (id: number) => Promise<unknown>;
  onDeleteOutbound: (id: number) => Promise<unknown>;
  replayingId: number | null;
  loading: boolean;
}

export const IntegrationInboundWebhooksTable: React.FC<Props> = ({
  stats,
  events,
  outboundWebhooks,
  onReplay,
  onDeleteOutbound,
  replayingId,
  loading,
}) => {
  return (
    <div className="space-y-6">
      {/* Stats bar */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <div className="p-3 rounded-lg border border-slate-100 bg-white">
          <div className="text-[11px] text-slate-500 font-medium">Total Inbound Events</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-slate-900">{(stats?.totalReceived ?? 0).toLocaleString()}</div>
        </div>
        <div className="p-3 rounded-lg border border-slate-100 bg-white">
          <div className="text-[11px] text-slate-500 font-medium">Processed Cleanly</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-emerald-500">{(stats?.processedSuccessfully ?? 0).toLocaleString()}</div>
        </div>
        <div className="p-3 rounded-lg border border-slate-100 bg-white">
          <div className="text-[11px] text-slate-500 font-medium">Failed / Dead-Letter</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-destructive">{(stats?.failedEvents ?? 0).toLocaleString()}</div>
        </div>
        <div className="p-3 rounded-lg border border-slate-100 bg-white">
          <div className="text-[11px] text-slate-500 font-medium">Avg Ingestion Latency</div>
          <div className="text-xl font-bold font-space-grotesk mt-1 text-amber-500">
            {stats?.avgLatencyMs != null ? `${stats.avgLatencyMs}ms` : '—'}
          </div>
        </div>
      </div>

      {/* Inbound stream table */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
        <div className="flex items-center justify-between">
          <div>
            <h4 className="text-sm font-semibold text-slate-900">Inbound Webhook Event Stream</h4>
            <p className="text-xs text-slate-500">Real-time incoming webhook notifications and HMAC signature audits</p>
          </div>
        </div>

        <div className="overflow-x-auto rounded-lg border border-slate-100">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-100/40 border-b border-slate-100 text-slate-500 uppercase text-[10px] font-semibold">
              <tr>
                <th className="py-2.5 px-3">Event ID / Provider</th>
                <th className="py-2.5 px-3">Status</th>
                <th className="py-2.5 px-3">Signature HMAC</th>
                <th className="py-2.5 px-3">Latency</th>
                <th className="py-2.5 px-3">Received At</th>
                <th className="py-2.5 px-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border/20">
              {loading ? (
                <tr><td colSpan={6} className="py-6 text-center text-slate-500 animate-pulse">Loading webhook events...</td></tr>
              ) : events.length === 0 ? (
                <tr><td colSpan={6} className="py-6 text-center text-slate-500">No inbound events recorded.</td></tr>
              ) : (
                events.map(ev => (
                  <tr key={ev.id} className="hover:bg-slate-50/20 transition">
                    <td className="py-2.5 px-3">
                      <div className="font-semibold text-slate-900">{ev.provider}</div>
                      <div className="text-[10px] text-slate-500 font-mono truncate max-w-[150px]">{ev.eventId ?? `ev_${ev.id}`}</div>
                    </td>
                    <td className="py-2.5 px-3">
                      <span className={`inline-flex items-center gap-1 text-[10px] font-semibold px-2 py-0.5 rounded-full ${
                        ev.status === 'PROCESSED' || ev.status === 'ACCEPTED' ? 'bg-emerald-500/10 text-emerald-500' : 'bg-destructive/10 text-destructive'
                      }`}>
                        {ev.status === 'PROCESSED' || ev.status === 'ACCEPTED' ? <CheckCircle2 className="w-3 h-3" /> : <XCircle className="w-3 h-3" />}
                        {ev.status}
                      </span>
                    </td>
                    <td className="py-2.5 px-3">
                      <span className={`inline-flex items-center gap-1 text-[11px] font-mono ${ev.signatureVerified ? 'text-emerald-500' : 'text-amber-500'}`}>
                        {ev.signatureVerified ? <ShieldCheck className="w-3 h-3" /> : <ShieldAlert className="w-3 h-3" />}
                        {ev.signatureVerified ? 'VALID' : 'UNVERIFIED'}
                      </span>
                    </td>
                    <td className="py-2.5 px-3 text-slate-500 font-mono">
                      {ev.deliveryDurationMs != null ? `${ev.deliveryDurationMs}ms` : '—'}
                    </td>
                    <td className="py-2.5 px-3 text-slate-500">{ev.receivedAt ? new Date(ev.receivedAt).toLocaleTimeString() : 'Just now'}</td>
                    <td className="py-2.5 px-3 text-right">
                      {ev.status === 'FAILED' && (
                        <button
                          onClick={() => onReplay(ev.id)}
                          disabled={replayingId === ev.id}
                          className="px-2 py-1 text-[11px] rounded bg-secondary hover:bg-secondary/80 text-slate-900 border border-slate-200 inline-flex items-center gap-1"
                        >
                          <RefreshCw className={`w-3 h-3 ${replayingId === ev.id ? 'animate-spin' : ''}`} />
                          Replay
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Outbound registered webhooks */}
      <div className="rounded-xl border border-slate-200 bg-white p-5 space-y-3">
        <h4 className="text-sm font-semibold text-slate-900">Outbound Platform Webhooks</h4>
        <div className="overflow-x-auto rounded-lg border border-slate-100">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-100/40 border-b border-slate-100 text-slate-500 uppercase text-[10px] font-semibold">
              <tr>
                <th className="py-2 px-3">Name</th>
                <th className="py-2 px-3">Target Endpoint URL</th>
                <th className="py-2 px-3">Subscribed Events</th>
                <th className="py-2 px-3">Status</th>
                <th className="py-2 px-3 text-right">Delete</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border/20">
              {outboundWebhooks.length === 0 ? (
                <tr><td colSpan={5} className="py-4 text-center text-slate-500">No outbound webhooks configured.</td></tr>
              ) : (
                outboundWebhooks.map(w => (
                  <tr key={w.id} className="hover:bg-slate-50/20 transition">
                    <td className="py-2 px-3 font-semibold text-slate-900 flex items-center gap-1.5">
                      <Radio className="w-3 h-3 text-blue-600" />
                      {w.name}
                    </td>
                    <td className="py-2 px-3 font-mono text-[11px] text-slate-500 truncate max-w-[220px]">{w.url}</td>
                    <td className="py-2 px-3 text-slate-500">{w.events}</td>
                    <td className="py-2 px-3">
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${w.active ? 'bg-emerald-500/10 text-emerald-500' : 'bg-slate-100 text-slate-500'}`}>
                        {w.active ? 'ACTIVE' : 'INACTIVE'}
                      </span>
                    </td>
                    <td className="py-2 px-3 text-right">
                      <button onClick={() => onDeleteOutbound(w.id)} className="p-1 text-slate-500 hover:text-destructive transition">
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
  );
};
