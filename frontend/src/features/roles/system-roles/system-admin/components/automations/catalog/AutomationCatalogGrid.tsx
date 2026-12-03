import React from 'react';
import { Layers, Zap, Send, ShieldCheck } from 'lucide-react';
import { AutomationCatalogItem } from '../../../types/system-admin-automations.types';

export const AutomationCatalogGrid: React.FC<{ catalog: AutomationCatalogItem | null; loading: boolean }> = ({
  catalog,
  loading,
}) => {
  if (loading) {
    return (
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {[1, 2].map((i) => (
          <div key={i} className="p-6 bg-white rounded-2xl border border-slate-200 h-64 animate-pulse" />
        ))}
      </div>
    );
  }

  const triggers = catalog?.triggers ? Object.entries(catalog.triggers) : [
    ['APPLICATION_SUBMITTED', 'Candidate completes and submits new job application.'],
    ['STAGE_CHANGED', 'Application workflow stage transitions to a new state.'],
    ['INTERVIEW_SCHEDULED', 'Calendar event created and confirmed for interview.'],
    ['FEEDBACK_SUBMITTED', 'Interviewer submits candidate evaluation scorecard.'],
    ['CANDIDATE_REJECTED', 'Application marked as rejected by recruiter or team.'],
  ];

  const actions = catalog?.actions ? Object.entries(catalog.actions) : [
    ['SEND_NOTIFICATION', 'Deliver real-time in-app notification to target user.'],
    ['SEND_EMAIL', 'Transactional email dispatch via SMTP gateway.'],
    ['TRIGGER_WEBHOOK', 'Secure HTTP POST delivery to registered external URL.'],
    ['UPDATE_APPLICATION_STATUS', 'Mutate candidate recruitment lifecycle state.'],
    ['CREATE_TASK', 'Spawn action item task assigned to hiring manager.'],
  ];

  return (
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 text-xs">
      {/* Event Triggers Card */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6 space-y-4">
        <div className="flex items-center gap-2.5 pb-3 border-b border-slate-100">
          <div className="p-2 bg-blue-50 text-blue-600 rounded-xl">
            <Zap className="w-4 h-4" />
          </div>
          <div>
            <h3 className="font-bold text-sm text-slate-900">Supported Event Triggers</h3>
            <p className="text-xs text-slate-500">Domain lifecycle events that invoke automation evaluations</p>
          </div>
        </div>

        <div className="divide-y divide-slate-100">
          {triggers.map(([key, desc]) => (
            <div key={key} className="py-3 flex flex-col gap-0.5">
              <span className="font-mono font-bold text-slate-900">{key}</span>
              <span className="text-slate-500 text-[11px]">{desc}</span>
            </div>
          ))}
        </div>
      </div>

      {/* Action Handlers Card */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6 space-y-4">
        <div className="flex items-center gap-2.5 pb-3 border-b border-slate-100">
          <div className="p-2 bg-emerald-50 text-emerald-600 rounded-xl">
            <Send className="w-4 h-4" />
          </div>
          <div>
            <h3 className="font-bold text-sm text-slate-900">Registered Action Handlers</h3>
            <p className="text-xs text-slate-500">Side-effect executors invoked upon condition match</p>
          </div>
        </div>

        <div className="divide-y divide-slate-100">
          {actions.map(([key, desc]) => (
            <div key={key} className="py-3 flex flex-col gap-0.5">
              <span className="font-mono font-bold text-slate-900">{key}</span>
              <span className="text-slate-500 text-[11px]">{desc}</span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
