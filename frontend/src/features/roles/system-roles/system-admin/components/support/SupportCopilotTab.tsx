import React, { useCallback, useEffect, useState } from 'react';
import { Sparkles, Bot, Cpu, Layers, RefreshCw, AlertTriangle, BarChart3 } from 'lucide-react';
import { systemAdminSupportApiPart5 } from '../../api/system-admin-support-api.part5';

interface CopilotTelemetryState {
  catalog: Array<Record<string, unknown>>;
  usage: Record<string, unknown> | null;
  aiMetrics: Record<string, unknown> | null;
  analyticsOverview: Record<string, unknown> | null;
  csatAnalytics: Record<string, unknown> | null;
}

export const SupportCopilotTab: React.FC = () => {
  const [data, setData] = useState<CopilotTelemetryState | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await systemAdminSupportApiPart5.getCopilotTelemetry();
      setData(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load Copilot & Analytics telemetry');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  if (loading) {
    return (
      <div className="bg-white p-8 rounded-2xl border border-slate-200 text-center text-xs text-slate-500">
        Loading live Copilot, AI governance, and CX telemetry...
      </div>
    );
  }

  if (error) {
    return (
      <div className="bg-rose-50 p-5 rounded-2xl border border-rose-200 flex items-center justify-between gap-4">
        <div className="flex items-center gap-2.5 text-xs text-rose-800">
          <AlertTriangle className="w-4 h-4 shrink-0" />
          <span>{error}</span>
        </div>
        <button
          type="button"
          onClick={() => void load()}
          className="px-3 py-1.5 rounded-lg bg-white border border-rose-300 text-xs font-semibold text-rose-700 hover:bg-rose-100 cursor-pointer"
        >
          Retry
        </button>
      </div>
    );
  }

  const usage = data?.usage || {};
  const ai = data?.aiMetrics || {};
  const overview = data?.analyticsOverview || {};
  const csat = data?.csatAnalytics || {};
  const catalog = data?.catalog || [];

  return (
    <div className="space-y-6">
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-xs flex items-center justify-between gap-4">
        <div>
          <h2 className="text-sm font-bold text-slate-900 flex items-center gap-2">
            <Sparkles className="w-4 h-4 text-blue-600" />
            <span>Omnichannel AI Support Copilot &amp; CX Governance</span>
          </h2>
          <p className="text-xs text-slate-500 mt-1">
            Live telemetry from Copilot catalog, AI provider governance, support analytics, and CSAT metrics.
          </p>
        </div>
        <button
          type="button"
          onClick={() => void load()}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
        >
          <RefreshCw className="w-3.5 h-3.5" />
          <span>Refresh</span>
        </button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="p-4 bg-white rounded-2xl border border-slate-200 space-y-1.5">
          <div className="flex items-center gap-2 text-xs text-slate-500"><Cpu className="w-4 h-4 text-blue-600" /><span>AI Executions</span></div>
          <div className="text-xl font-bold text-slate-900">{String(ai.totalExecutions ?? usage.totalRequests ?? 0)}</div>
          <div className="text-[11px] text-slate-500">Avg latency: {String(ai.averageLatencyMs ?? usage.avgLatencyMs ?? '—')} ms</div>
        </div>
        <div className="p-4 bg-white rounded-2xl border border-slate-200 space-y-1.5">
          <div className="flex items-center gap-2 text-xs text-slate-500"><Bot className="w-4 h-4 text-emerald-600" /><span>Copilot Capabilities</span></div>
          <div className="text-xl font-bold text-slate-900">{catalog.length}</div>
          <div className="text-[11px] text-slate-500">Active drafts: {String(usage.draftsGenerated ?? usage.totalDrafts ?? 0)}</div>
        </div>
        <div className="p-4 bg-white rounded-2xl border border-slate-200 space-y-1.5">
          <div className="flex items-center gap-2 text-xs text-slate-500"><BarChart3 className="w-4 h-4 text-indigo-600" /><span>CSAT Score</span></div>
          <div className="text-xl font-bold text-slate-900">{String(csat.averageScore ?? csat.csatScore ?? '—')}</div>
          <div className="text-[11px] text-slate-500">Responses: {String(csat.totalResponses ?? csat.responseCount ?? 0)}</div>
        </div>
        <div className="p-4 bg-white rounded-2xl border border-slate-200 space-y-1.5">
          <div className="flex items-center gap-2 text-xs text-slate-500"><Layers className="w-4 h-4 text-amber-600" /><span>Ticket Volume</span></div>
          <div className="text-xl font-bold text-slate-900">{String(overview.totalTickets ?? overview.openTickets ?? 0)}</div>
          <div className="text-[11px] text-slate-500">SLA compliance: {String(overview.slaComplianceRate ?? '—')}</div>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 overflow-hidden">
        <div className="px-5 py-3.5 border-b border-slate-200 flex items-center justify-between">
          <h3 className="text-xs font-bold uppercase tracking-wider text-slate-600">Registered Copilot Capabilities</h3>
          <span className="text-xs text-slate-500">{catalog.length} capabilities</span>
        </div>
        {catalog.length === 0 ? (
          <div className="p-6 text-center text-xs text-slate-500">No copilot capabilities returned by catalog endpoint.</div>
        ) : (
          <div className="divide-y divide-slate-100">
            {catalog.map((item, idx) => (
              <div key={String(item.key || item.id || idx)} className="px-5 py-3 flex items-center justify-between gap-4 text-xs">
                <div>
                  <div className="font-semibold text-slate-900">{String(item.name || item.title || item.key || `Capability #${idx + 1}`)}</div>
                  {Boolean(item.description) && <div className="text-slate-500 mt-0.5">{String(item.description)}</div>}
                </div>
                <span className="px-2 py-0.5 rounded-full text-[11px] font-mono bg-slate-100 text-slate-700">
                  {String(item.status || (item.enabled === false ? 'DISABLED' : 'ACTIVE'))}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
