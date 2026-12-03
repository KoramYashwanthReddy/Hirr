import React, { useState } from 'react';
import { Bot, Play, CheckCircle2, AlertTriangle, ArrowRight } from 'lucide-react';
import { CreateAutomationRulePayload } from '../../../types/system-admin-automations.types';

interface Props {
  onSave: (payload: CreateAutomationRulePayload) => Promise<unknown>;
  onValidate: (payload: Record<string, unknown>) => Promise<boolean>;
  saving: boolean;
  validating: boolean;
  validationResult: { valid: boolean; errors?: string[] } | null;
}

export const AutomationRuleBuilderForm: React.FC<Props> = ({
  onSave,
  onValidate,
  saving,
  validating,
  validationResult,
}) => {
  const [name, setName] = useState('');
  const [ruleCode, setRuleCode] = useState('');
  const [description, setDescription] = useState('');
  const [eventType, setEventType] = useState('APPLICATION_SUBMITTED');
  const [actionType, setActionType] = useState('SEND_NOTIFICATION');
  const [priority, setPriority] = useState(1);
  const [delayMinutes, setDelayMinutes] = useState(0);
  const [conditionsJson, setConditionsJson] = useState('');
  const [actionConfigJson, setActionConfigJson] = useState('');
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const eventTypes = [
    'APPLICATION_SUBMITTED', 'STAGE_CHANGED', 'INTERVIEW_SCHEDULED',
    'FEEDBACK_SUBMITTED', 'OFFER_EXTENDED', 'OFFER_ACCEPTED',
    'CANDIDATE_REJECTED', 'SLA_BREACH_WARNING',
  ];

  const actionTypes = [
    'SEND_NOTIFICATION', 'SEND_EMAIL', 'TRIGGER_WEBHOOK',
    'UPDATE_APPLICATION_STATUS', 'SCHEDULE_INTERVIEW_REMINDER',
    'ESCALATE_TICKET', 'CREATE_TASK',
  ];

  const handleValidate = () => {
    let parsedConditions: Record<string, unknown> = {};
    let parsedAction: Record<string, unknown> = {};
    try {
      if (conditionsJson.trim()) parsedConditions = JSON.parse(conditionsJson.trim());
      if (actionConfigJson.trim()) parsedAction = JSON.parse(actionConfigJson.trim());
    } catch { /* ignore */ }

    onValidate({
      name,
      eventType,
      actionType,
      conditions: parsedConditions,
      actionConfig: parsedAction,
    });
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    setSuccessMsg(null);
    const res = await onSave({
      name: name.trim(),
      ruleCode: ruleCode.trim() || undefined,
      description: description.trim() || undefined,
      eventType,
      actionType,
      priority,
      delayMinutes,
      conditions: conditionsJson.trim() || undefined,
      actionConfig: actionConfigJson.trim() || undefined,
      enabled: true,
    });
    if (res) {
      setSuccessMsg('Automation rule created successfully.');
      setName('');
      setRuleCode('');
      setDescription('');
      setConditionsJson('');
      setActionConfigJson('');
    }
  };

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6 space-y-6">
      <div className="flex items-center gap-3 pb-4 border-b border-slate-100">
        <div className="p-2.5 bg-blue-50 text-blue-600 rounded-xl">
          <Bot className="w-5 h-5" />
        </div>
        <div>
          <h3 className="font-bold text-sm text-slate-900">Declarative Rule Authoring Studio</h3>
          <p className="text-xs text-slate-500">Configure trigger events, JSON conditions, and automated side-effect actions</p>
        </div>
      </div>

      {successMsg && (
        <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
          <span>{successMsg}</span>
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-5 text-xs">
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div className="md:col-span-2">
            <label className="font-bold text-slate-700 block mb-1">Rule Name</label>
            <input
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Auto-Notify Recruiter on Candidate Stage Advance"
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
            />
          </div>
          <div>
            <label className="font-bold text-slate-700 block mb-1">Rule Code (Optional)</label>
            <input
              type="text"
              value={ruleCode}
              onChange={(e) => setRuleCode(e.target.value)}
              placeholder="e.g. R-STAGE-ADVANCE"
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none"
            />
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          <div>
            <label className="font-bold text-slate-700 block mb-1">Event Trigger</label>
            <select
              value={eventType}
              onChange={(e) => setEventType(e.target.value)}
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none"
            >
              {eventTypes.map((ev) => (
                <option key={ev} value={ev}>{ev}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="font-bold text-slate-700 block mb-1">Action Type</label>
            <select
              value={actionType}
              onChange={(e) => setActionType(e.target.value)}
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none"
            >
              {actionTypes.map((ac) => (
                <option key={ac} value={ac}>{ac}</option>
              ))}
            </select>
          </div>
          <div>
            <label className="font-bold text-slate-700 block mb-1">Priority Rank (1-100)</label>
            <input
              type="number"
              min="1"
              max="100"
              value={priority}
              onChange={(e) => setPriority(Number(e.target.value))}
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
            />
          </div>
          <div>
            <label className="font-bold text-slate-700 block mb-1">Execution Delay (Minutes)</label>
            <input
              type="number"
              min="0"
              max="1440"
              value={delayMinutes}
              onChange={(e) => setDelayMinutes(Number(e.target.value))}
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
            />
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div>
            <label className="font-bold text-slate-700 block mb-1">Condition Predicates JSON (Optional)</label>
            <textarea
              rows={4}
              value={conditionsJson}
              onChange={(e) => setConditionsJson(e.target.value)}
              placeholder='e.g. {"stage": "INTERVIEW_2", "scoreGte": 85}'
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none"
            />
          </div>
          <div>
            <label className="font-bold text-slate-700 block mb-1">Action Parameters JSON (Optional)</label>
            <textarea
              rows={4}
              value={actionConfigJson}
              onChange={(e) => setActionConfigJson(e.target.value)}
              placeholder='e.g. {"template": "stage_advance_alert", "channel": "SLACK_OR_EMAIL"}'
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none"
            />
          </div>
        </div>

        {/* Validation Results Notice */}
        {validationResult && (
          <div className={`p-3.5 rounded-xl border text-xs ${
            validationResult.valid ? 'bg-emerald-50 border-emerald-200 text-emerald-800' : 'bg-rose-50 border-rose-200 text-rose-800'
          }`}>
            <div className="flex items-center gap-2 font-bold">
              {validationResult.valid ? <CheckCircle2 className="w-4 h-4 text-emerald-600" /> : <AlertTriangle className="w-4 h-4 text-rose-600" />}
              <span>{validationResult.valid ? 'Rule Definition Validated' : 'Validation Issues Detected'}</span>
            </div>
            {validationResult.errors && validationResult.errors.length > 0 && (
              <ul className="list-disc pl-5 mt-1 space-y-0.5">
                {validationResult.errors.map((err, i) => (
                  <li key={i}>{err}</li>
                ))}
              </ul>
            )}
          </div>
        )}

        <div className="pt-4 border-t border-slate-100 flex items-center justify-between">
          <button
            type="button"
            onClick={handleValidate}
            disabled={validating}
            className="px-4 py-2 text-xs font-semibold rounded-xl border border-slate-200 hover:bg-slate-50 text-slate-700 cursor-pointer"
          >
            {validating ? 'Validating…' : 'Validate Definition'}
          </button>
          <button
            type="submit"
            disabled={saving || !name.trim()}
            className="px-5 py-2.5 text-xs font-semibold rounded-xl bg-blue-600 hover:bg-blue-700 text-white shadow-xs inline-flex items-center gap-1.5 cursor-pointer disabled:opacity-50"
          >
            <span>{saving ? 'Creating Rule…' : 'Publish Automation Rule'}</span>
            <ArrowRight className="w-4 h-4" />
          </button>
        </div>
      </form>
    </div>
  );
};
