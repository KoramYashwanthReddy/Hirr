import React from 'react';
import { CircuitBreakerMetrics } from '../../types/system-admin-integrations.types';
import { ShieldAlert, RotateCcw, Power, CheckCircle2 } from 'lucide-react';

interface Props {
  circuits: CircuitBreakerMetrics[];
  onTrip: (key: string) => Promise<unknown>;
  onReset: (key: string) => Promise<unknown>;
  actingKey: string | null;
  loading: boolean;
}

export const IntegrationCircuitBreakersTable: React.FC<Props> = ({
  circuits,
  onTrip,
  onReset,
  actingKey,
  loading,
}) => {
  return (
    <div className="rounded-xl border border-border/40 bg-card/60 p-5 space-y-4">
      <div className="flex items-center justify-between">
        <div>
          <h3 className="text-base font-semibold text-foreground flex items-center gap-2">
            <ShieldAlert className="w-4 h-4 text-amber-500" />
            Resilience & Circuit Breaker Observability
          </h3>
          <p className="text-xs text-muted-foreground">Outbound provider fault isolation, automatic half-open recovery, and trip controls</p>
        </div>
      </div>

      <div className="overflow-x-auto rounded-lg border border-border/30">
        <table className="w-full text-left text-xs">
          <thead className="bg-muted/40 border-b border-border/30 text-muted-foreground uppercase text-[10px] font-semibold">
            <tr>
              <th className="py-2.5 px-3">Circuit Key</th>
              <th className="py-2.5 px-3">State</th>
              <th className="py-2.5 px-3">Failure Rate</th>
              <th className="py-2.5 px-3">Calls (Total / Failed)</th>
              <th className="py-2.5 px-3">Trip Count</th>
              <th className="py-2.5 px-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border/20">
            {loading ? (
              <tr><td colSpan={6} className="py-8 text-center text-muted-foreground animate-pulse">Loading circuit breaker states...</td></tr>
            ) : circuits.length === 0 ? (
              <tr><td colSpan={6} className="py-8 text-center text-muted-foreground">All circuits operational (zero faulted breakers).</td></tr>
            ) : (
              circuits.map(c => {
                const isClosed = c.state === 'CLOSED';
                const isOpen = c.state === 'OPEN';
                return (
                  <tr key={c.circuitKey} className="hover:bg-muted/20 transition">
                    <td className="py-3 px-3 font-mono font-medium text-foreground">{c.circuitKey}</td>
                    <td className="py-3 px-3">
                      <span className={`inline-flex items-center gap-1 text-[11px] font-semibold px-2.5 py-0.5 rounded-full ${
                        isClosed ? 'bg-emerald-500/10 text-emerald-500' : isOpen ? 'bg-destructive/10 text-destructive' : 'bg-amber-500/10 text-amber-500'
                      }`}>
                        {isClosed ? <CheckCircle2 className="w-3 h-3" /> : <Power className="w-3 h-3" />}
                        {c.state}
                      </span>
                    </td>
                    <td className="py-3 px-3 font-mono font-semibold text-foreground">{c.failureRatePercentage.toFixed(1)}%</td>
                    <td className="py-3 px-3 text-muted-foreground font-mono">{c.totalCalls} / <span className="text-destructive">{c.failedCalls}</span></td>
                    <td className="py-3 px-3 text-muted-foreground font-mono">{c.tripCount}</td>
                    <td className="py-3 px-3 text-right space-x-1.5">
                      <button
                        onClick={() => onReset(c.circuitKey)}
                        disabled={actingKey === c.circuitKey || isClosed}
                        className="px-2 py-1 text-[11px] rounded bg-secondary hover:bg-secondary/80 text-foreground border border-border/40 inline-flex items-center gap-1 disabled:opacity-40"
                      >
                        <RotateCcw className="w-3 h-3" />
                        Reset
                      </button>
                      <button
                        onClick={() => onTrip(c.circuitKey)}
                        disabled={actingKey === c.circuitKey || isOpen}
                        className="px-2 py-1 text-[11px] rounded bg-destructive/10 hover:bg-destructive/20 text-destructive border border-destructive/20 inline-flex items-center gap-1 disabled:opacity-40"
                      >
                        <Power className="w-3 h-3" />
                        Force Trip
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
