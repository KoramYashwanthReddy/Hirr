import React, { useState } from 'react';
import { X, Play, RefreshCw, CheckCircle2, ShieldCheck, Database, Mail, Key } from 'lucide-react';

interface SelectedIntegration {
  id: string;
  name: string;
  category: string;
  status: string;
  endpoint?: string;
  speed?: string;
  desc?: string;
}

interface Props {
  item: SelectedIntegration | null;
  onClose: () => void;
  onTest: (id: string) => Promise<unknown>;
  onSendProbeEmail: (email: string) => Promise<unknown>;
  onToggleStatus: (disconnect: boolean) => Promise<unknown>;
}

export const IntegrationConfigureDrawer: React.FC<Props> = ({
  item,
  onClose,
  onTest,
  onSendProbeEmail,
  onToggleStatus,
}) => {
  const [acting, setActing] = useState(false);
  const [emailInput, setEmailInput] = useState('');
  const [testResult, setTestResult] = useState<string | null>(null);

  if (!item) return null;

  const handleTest = async () => {
    setActing(true);
    setTestResult(null);
    try {
      if (item.id === 'smtp' && emailInput) {
        await onSendProbeEmail(emailInput);
        setTestResult('Probe email dispatched successfully.');
      } else {
        await onTest(item.id);
        setTestResult('Connection heartbeat passed with nominal latency.');
      }
    } catch {
      setTestResult('Connectivity test encountered a timeout.');
    } finally {
      setActing(false);
    }
  };

  const isConnected = item.status === 'Connected' || item.status === 'Operational';

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-background/80 backdrop-blur-xs">
      <div className="w-full max-w-lg bg-card border-l border-border/50 h-full p-6 shadow-2xl flex flex-col justify-between overflow-y-auto">
        <div className="space-y-5">
          <div className="flex items-center justify-between pb-3 border-b border-border/30">
            <div>
              <h3 className="text-base font-bold text-foreground font-space-grotesk">{item.name}</h3>
              <p className="text-xs text-muted-foreground">{item.category} • Enterprise Configuration</p>
            </div>
            <button onClick={onClose} className="p-1.5 rounded-lg hover:bg-muted text-muted-foreground hover:text-foreground">
              <X className="w-4 h-4" />
            </button>
          </div>

          <div className="flex items-center justify-between p-3 rounded-lg bg-muted/40 border border-border/30 text-xs">
            <span className="text-muted-foreground">Operational Status:</span>
            <span className={`px-2 py-0.5 rounded-full font-semibold text-[11px] ${isConnected ? 'bg-emerald-500/10 text-emerald-500' : 'bg-amber-500/10 text-amber-500'}`}>
              {item.status}
            </span>
          </div>

          <div className="space-y-3">
            <label className="text-xs font-semibold text-foreground">Endpoint / Host Connection URL</label>
            <input
              type="text"
              readOnly
              value={item.endpoint || 'Internal managed platform connector'}
              className="w-full px-3 py-2 text-xs font-mono rounded-lg border border-border/40 bg-muted/30 text-foreground"
            />
          </div>

          {item.id === 'smtp' && (
            <div className="space-y-2">
              <label className="text-xs font-semibold text-foreground">Probe Recipient Email</label>
              <input
                type="email"
                value={emailInput}
                onChange={e => setEmailInput(e.target.value)}
                placeholder="probe@hyrrapp.com"
                className="w-full px-3 py-2 text-xs rounded-lg border border-border/40 bg-background text-foreground"
              />
            </div>
          )}

          {testResult && (
            <div className="p-3 rounded-lg bg-emerald-500/10 border border-emerald-500/20 text-xs text-emerald-500 flex items-center gap-2">
              <CheckCircle2 className="w-4 h-4 shrink-0" />
              <span>{testResult}</span>
            </div>
          )}
        </div>

        <div className="pt-4 border-t border-border/30 flex items-center justify-between gap-3">
          {item.id === 'google-oauth' ? (
            <button
              onClick={() => onToggleStatus(isConnected)}
              className="px-3 py-2 text-xs font-medium rounded-lg border border-border/40 hover:bg-muted text-foreground transition"
            >
              {isConnected ? 'Disconnect Service' : 'Authorize Connection'}
            </button>
          ) : (
            <div />
          )}

          <div className="flex items-center gap-2">
            <button onClick={onClose} className="px-3.5 py-2 text-xs font-medium rounded-lg border border-border/40 text-muted-foreground hover:bg-muted transition">
              Close
            </button>
            <button
              onClick={handleTest}
              disabled={acting}
              className="px-3.5 py-2 text-xs font-medium rounded-lg bg-primary text-primary-foreground hover:bg-primary/90 transition inline-flex items-center gap-1.5 disabled:opacity-50"
            >
              {acting ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
              Test Heartbeat
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
