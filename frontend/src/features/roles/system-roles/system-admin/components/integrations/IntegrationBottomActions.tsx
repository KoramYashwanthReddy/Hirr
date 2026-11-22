import React, { useState } from 'react';
import { Send, RotateCcw } from 'lucide-react';

interface Props {
  onSendProbeEmail: (email: string) => Promise<void>;
  onRegenerateApiKey: () => Promise<void>;
}

export const IntegrationBottomActions: React.FC<Props> = ({ onSendProbeEmail, onRegenerateApiKey }) => {
  const [email, setEmail] = useState('');
  const [sendingProbe, setSendingProbe] = useState(false);
  const [regenerating, setRegenerating] = useState(false);

  const handleProbe = async () => {
    if (!email.trim()) return;
    setSendingProbe(true);
    try { await onSendProbeEmail(email.trim()); } finally { setSendingProbe(false); }
  };

  const handleRegenerate = async () => {
    setRegenerating(true);
    try { await onRegenerateApiKey(); } finally { setRegenerating(false); }
  };

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
      <div className="rounded-xl border border-border/40 bg-card/60 backdrop-blur-sm px-5 py-4 flex items-center gap-3">
        <input
          type="email"
          value={email}
          onChange={e => setEmail(e.target.value)}
          onKeyDown={e => e.key === 'Enter' && handleProbe()}
          placeholder="test@domain.com"
          className="flex-1 bg-background/60 border border-border/40 rounded-lg px-3 py-2 text-sm text-foreground placeholder:text-muted-foreground focus:outline-none focus:ring-2 focus:ring-primary/40"
        />
        <button
          onClick={handleProbe}
          disabled={sendingProbe || !email.trim()}
          className="flex items-center gap-2 px-4 py-2 text-xs font-semibold rounded-lg border border-border/40 bg-background/60 hover:bg-muted text-foreground disabled:opacity-50 transition-colors whitespace-nowrap"
        >
          <Send className="w-3.5 h-3.5" />
          {sendingProbe ? 'Sending…' : 'Send Probe Email'}
        </button>
      </div>
      <div className="rounded-xl border border-border/40 bg-card/60 backdrop-blur-sm px-5 py-4 flex items-center justify-end">
        <button
          onClick={handleRegenerate}
          disabled={regenerating}
          className="flex items-center gap-2 px-4 py-2 text-xs font-semibold rounded-lg border border-border/40 bg-background/60 hover:bg-muted text-foreground disabled:opacity-50 transition-colors"
        >
          <RotateCcw className={`w-3.5 h-3.5 ${regenerating ? 'animate-spin' : ''}`} />
          {regenerating ? 'Regenerating…' : 'Regenerate API Key'}
        </button>
      </div>
    </div>
  );
};
