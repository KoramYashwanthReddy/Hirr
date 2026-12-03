import React, { useState } from 'react';
import { Play, Sparkles } from 'lucide-react';
import {
  DiagnosticEvaluationRequest,
  FeatureFlagItem,
  EnvironmentItem,
} from '../../../types/system-admin-features.types';

interface Props {
  evaluating: boolean;
  onEvaluate: (req: DiagnosticEvaluationRequest) => Promise<unknown>;
  features?: FeatureFlagItem[];
  environments?: EnvironmentItem[];
}

export const DiagnosticSimulatorForm: React.FC<Props> = ({
  evaluating,
  onEvaluate,
  features = [],
  environments = [],
}) => {
  const [featureKey, setFeatureKey] = useState('');
  const [environmentKey, setEnvironmentKey] = useState(environments[0]?.key || '');
  const [userId, setUserId] = useState('');
  const [companyId, setCompanyId] = useState('');
  const [role, setRole] = useState('');
  const [attributesJson, setAttributesJson] = useState('');

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!featureKey.trim()) return;

    let parsedAttributes: Record<string, unknown> | undefined;
    try {
      if (attributesJson.trim()) parsedAttributes = JSON.parse(attributesJson.trim());
    } catch { /* ignore */ }

    onEvaluate({
      featureKey: featureKey.trim(),
      environmentKey: environmentKey || undefined,
      userId: userId.trim() ? Number(userId.trim()) : undefined,
      companyId: companyId.trim() ? Number(companyId.trim()) : undefined,
      role: role.trim() || undefined,
      attributes: parsedAttributes,
    });
  };

  return (
    <div className="bg-white rounded-2xl border border-slate-200/90 shadow-xs p-6 space-y-5">
      <div className="flex items-center gap-2.5 pb-4 border-b border-slate-100">
        <div className="p-2 rounded-xl bg-blue-50 text-blue-600">
          <Sparkles className="w-4 h-4" />
        </div>
        <div>
          <h3 className="font-bold text-sm text-slate-900">Flag Resolution Simulator</h3>
          <p className="text-xs text-slate-500">Simulate exact targeting, tenant override, and percentage hashing decisions</p>
        </div>
      </div>

      <form onSubmit={handleSubmit} className="space-y-4 text-xs">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div>
            <label className="font-bold text-slate-700 block mb-1">Target Feature Flag</label>
            {features.length > 0 ? (
              <select
                value={featureKey}
                onChange={(e) => setFeatureKey(e.target.value)}
                required
                className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none"
              >
                <option value="">Select a registered flag...</option>
                {features.map((f) => (
                  <option key={f.id} value={f.flagKey}>
                    {f.name} ({f.flagKey})
                  </option>
                ))}
              </select>
            ) : (
              <input
                type="text"
                required
                value={featureKey}
                onChange={(e) => setFeatureKey(e.target.value)}
                placeholder="Enter flag key..."
                className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none"
              />
            )}
          </div>

          <div>
            <label className="font-bold text-slate-700 block mb-1">Target Environment</label>
            <select
              value={environmentKey}
              onChange={(e) => setEnvironmentKey(e.target.value)}
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
            >
              {environments.length > 0 ? (
                environments.map((env) => (
                  <option key={env.id} value={env.key}>
                    {env.name} ({env.key})
                  </option>
                ))
              ) : (
                <option value="">All Environments</option>
              )}
            </select>
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div>
            <label className="font-bold text-slate-700 block mb-1">Simulated User ID (Optional)</label>
            <input
              type="number"
              value={userId}
              onChange={(e) => setUserId(e.target.value)}
              placeholder="e.g. 101"
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
            />
          </div>

          <div>
            <label className="font-bold text-slate-700 block mb-1">Simulated Company ID (Optional)</label>
            <input
              type="number"
              value={companyId}
              onChange={(e) => setCompanyId(e.target.value)}
              placeholder="e.g. 42"
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
            />
          </div>

          <div>
            <label className="font-bold text-slate-700 block mb-1">Evaluation Role (Optional)</label>
            <select
              value={role}
              onChange={(e) => setRole(e.target.value)}
              className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white focus:outline-none"
            >
              <option value="">Any / Unspecified</option>
              <option value="SUPER_ADMIN">SUPER_ADMIN</option>
              <option value="COMPANY_ADMIN">COMPANY_ADMIN</option>
              <option value="RECRUITER">RECRUITER</option>
              <option value="CANDIDATE">CANDIDATE</option>
            </select>
          </div>
        </div>

        <div>
          <label className="font-bold text-slate-700 block mb-1">Context Attributes JSON (Optional)</label>
          <textarea
            rows={3}
            value={attributesJson}
            onChange={(e) => setAttributesJson(e.target.value)}
            placeholder='e.g. {"tier": "ENTERPRISE", "country": "US"}'
            className="w-full border border-slate-200 rounded-xl p-2.5 bg-slate-50 focus:bg-white font-mono focus:outline-none"
          />
        </div>

        <button
          type="submit"
          disabled={evaluating || !featureKey}
          className="px-4 py-2.5 text-xs font-semibold rounded-xl bg-blue-600 hover:bg-blue-700 text-white shadow-xs inline-flex items-center gap-1.5 transition-colors cursor-pointer disabled:opacity-50"
        >
          <Play className="w-3.5 h-3.5" />
          {evaluating ? 'Simulating Evaluation…' : 'Run Diagnostics Simulation'}
        </button>
      </form>
    </div>
  );
};
