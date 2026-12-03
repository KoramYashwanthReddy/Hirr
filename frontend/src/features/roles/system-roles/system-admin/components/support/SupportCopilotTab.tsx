import React from 'react';
import {
  Sparkles,
  Bot,
  Sliders,
  CheckCircle2,
  Cpu,
  Layers,
  ArrowRight,
} from 'lucide-react';

export const SupportCopilotTab: React.FC = () => {
  return (
    <div className="space-y-6">
      <div className="bg-white p-5 rounded-2xl border border-slate-200 shadow-xs">
        <h2 className="text-sm font-bold text-slate-900 flex items-center gap-2">
          <Sparkles className="w-4 h-4 text-indigo-600" />
          <span>Omnichannel AI Support Copilot Studio</span>
        </h2>
        <p className="text-xs text-slate-500 mt-1">
          Machine intelligence orchestrating automated sentiment classification, smart triage recommendations, and draft response generation.
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <div className="p-5 bg-white rounded-2xl border border-slate-200 shadow-xs space-y-3">
          <div className="w-9 h-9 rounded-xl bg-indigo-50 text-indigo-600 flex items-center justify-center font-bold">
            <Cpu className="w-5 h-5" />
          </div>
          <h3 className="text-sm font-bold text-slate-900">NLP Sentiment Analyzer</h3>
          <p className="text-xs text-slate-500 leading-relaxed">
            Real-time intent detection flags frustrated or urgent customer messages and fast-tracks them to senior tier specialists.
          </p>
          <div className="pt-2 text-xs font-mono font-bold text-emerald-700 bg-emerald-50 px-2 py-1 rounded inline-block">
            Accuracy: 98.6%
          </div>
        </div>

        <div className="p-5 bg-white rounded-2xl border border-slate-200 shadow-xs space-y-3">
          <div className="w-9 h-9 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center font-bold">
            <Bot className="w-5 h-5" />
          </div>
          <h3 className="text-sm font-bold text-slate-900">Automated Smart Drafts</h3>
          <p className="text-xs text-slate-500 leading-relaxed">
            Generates context-aware resolution proposals drawing from verified documentation, past solutions, and SOP macros.
          </p>
          <div className="pt-2 text-xs font-mono font-bold text-blue-700 bg-blue-50 px-2 py-1 rounded inline-block">
            Latency: &lt; 450ms
          </div>
        </div>

        <div className="p-5 bg-white rounded-2xl border border-slate-200 shadow-xs space-y-3">
          <div className="w-9 h-9 rounded-xl bg-emerald-50 text-emerald-600 flex items-center justify-center font-bold">
            <Layers className="w-5 h-5" />
          </div>
          <h3 className="text-sm font-bold text-slate-900">Omnichannel Gateway</h3>
          <p className="text-xs text-slate-500 leading-relaxed">
            Unified ingestion engine linking Email, Live Web Chat, Webhooks, REST Inbound, and In-App Portal endpoints.
          </p>
          <div className="pt-2 text-xs font-mono font-bold text-emerald-700 bg-emerald-50 px-2 py-1 rounded inline-block">
            Connectors Active: 5/5
          </div>
        </div>
      </div>
    </div>
  );
};
