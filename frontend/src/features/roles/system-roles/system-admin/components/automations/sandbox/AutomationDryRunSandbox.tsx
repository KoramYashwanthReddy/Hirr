import React, { useState } from 'react';
import { Play, ShieldCheck, CheckCircle2, XCircle, AlertTriangle, Sparkles } from 'lucide-react';
import {
  WorkflowDryRunPayload,
  WorkflowDryRunResult,
} from '../../../types/system-admin-automations.types';

interface Props {
  onRunSimulation: (payload: WorkflowDryRunPayload) => Promise<unknown>;
  running: boolean;
  result: WorkflowDryRunResult | null;
  onClear: () => void;
}

export const AutomationDryRunSandbox: React.FC<Props> = ({
  onRunSimulation,
  running,
  result,
}) => {
  const [eventType, setEventType] = useState('APPLICATION_SUBMITTED');
  const [workflowId, setWorkflowId] = useState('');
  const [payloadJson, setPayloadJson] = useState('{\n  "candidateId": 101,\n  "jobId": 42,\n  "stage": "STAGE_ADVANCED",\n  "score": 92\n}');

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    let parsed: Record<string, unknown> = {};
    try {
      if (payloadJson.trim()) parsed = JSON.parse(payloadJson.trim());
    } catch { /* ignore */ }

    onRunSimulation({
      eventType,
      workflowId: workflowId.trim() ? Number(workflowId.trim()) : undefined,
      eventPayload: parsed,
    });
  };

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6 space-y-4">
        <div className="flex items-center justify-between pb-4 border-b border-slate-100">
          <div className="flex items-center gap-2.5">
            <div className="p-2 bg-indigo-50 text-indigo-600 rounded-xl">
              <Sparkles className="w-5 h-5" />
            </div>
            <div>
              <h3 className="font-bold text-sm text-slate-900">Zero-Mutation Dry-Run Simulator</h3>
              <p className="text-xs text-slate-500">Test automation evaluation without sending emails, invoking webhooks, or mutating database records</p>
            </div>
          </div>
          <span className="inline-flex items-center gap-1 px-3 py-1 rounded-full text-xs font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
            <ShieldCheck className="w-3.5 h-3.5" /> 100% Side-Effect Isolated
          </span>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4 text-xs">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div>
              <label className="font-bold text-slate-700 block mb-1">Simulated Event Type</label>
              <select
                value={eventType}
                onChange={(e) => setEventType(e.target.value)}
                className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none"
              >
                <option value="APPLICATION_SUBMITTED">APPLICATION_SUBMITTED</option>
                <option value="STAGE_CHANGED">STAGE_CHANGED</option>
                <option value="INTERVIEW_SCHEDULED">INTERVIEW_SCHEDULED</option>
                <option value="FEEDBACK_SUBMITTED">FEEDBACK_SUBMITTED</option>
              </select>
            </div>

            <div>
              <label className="font-bold text-slate-700 block mb-1">Target Workflow ID (Optional)</label>
              <input
                type="number"
                value={workflowId}
                onChange={(e) => setWorkflowId(e.target.value)}
                placeholder="Leave blank to test against all matching rules"
                className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
              />
            </div>
          </div>

          <div>
            <label className="font-bold text-slate-700 block mb-1">Event Payload JSON</label>
            <textarea
              rows={4}
              value={payloadJson}
              onChange={(e) => setPayloadJson(e.target.value)}
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none"
            />
          </div>

          <button
            type="submit"
            disabled={running}
            className="px-4 py-2.5 text-xs font-semibold rounded-xl bg-blue-600 hover:bg-blue-700 text-white shadow-xs inline-flex items-center gap-1.5 cursor-pointer disabled:opacity-50"
          >
            <Play className="w-3.5 h-3.5" />
            {running ? 'Executing Dry Run…' : 'Execute Sandbox Simulation'}
          </button>
        </form>
      </div>

      {/* Result Card */}
      {result && (
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6 space-y-5 animate-in fade-in duration-200">
          <div className="flex items-center justify-between pb-4 border-b border-slate-100">
            <div>
              <h4 className="font-bold text-sm text-slate-900 font-space-grotesk">
                Simulation Outcome: {result.overallStatus || 'EVALUATED'}
              </h4>
              <p className="text-xs text-slate-500 mt-0.5">
                Trigger: {result.triggerMatched ? 'Matched' : 'Unmatched'} • Conditions: {result.conditionsMatched ? 'Passed' : 'Failed'}
              </p>
            </div>
            <span className={`px-3 py-1 rounded-full text-xs font-bold uppercase tracking-wider ${
              result.conditionsMatched ? 'bg-emerald-50 text-emerald-700 border border-emerald-200' : 'bg-amber-50 text-amber-700 border border-amber-200'
            }`}>
              {result.conditionsMatched ? 'PROPOSED ACTION READY' : 'NO ACTION DISPATCHED'}
            </span>
          </div>

          {result.conditionDetails && result.conditionDetails.length > 0 && (
            <div className="space-y-2">
              <span className="font-bold text-xs text-slate-700 block">Condition Evaluation Trace</span>
              <div className="divide-y divide-slate-100 border border-slate-200 rounded-xl overflow-hidden text-xs">
                {result.conditionDetails.map((cond, idx) => (
                  <div key={idx} className="p-3 bg-slate-50/50 flex items-center justify-between">
                    <span className="font-mono text-slate-800">{cond.field} {cond.operator} {cond.expectedValue}</span>
                    <span className={`inline-flex items-center gap-1 font-bold ${cond.matched ? 'text-emerald-600' : 'text-rose-600'}`}>
                      {cond.matched ? <CheckCircle2 className="w-3.5 h-3.5" /> : <XCircle className="w-3.5 h-3.5" />}
                      {cond.matched ? 'MATCH' : 'MISMATCH'}
                    </span>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
