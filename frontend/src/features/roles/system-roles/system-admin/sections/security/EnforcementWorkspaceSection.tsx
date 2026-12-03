import React, { useState } from 'react';
import { RefreshCw, ShieldAlert } from 'lucide-react';
import { useEnforcementWorkspace } from '../../hooks/useEnforcementWorkspace';
import { EnforcementSummaryCards } from '../../components/security/enforcement/EnforcementSummaryCards';
import { DomainAdapterRegistryPanel } from '../../components/security/enforcement/DomainAdapterRegistryPanel';
import { EnforcementPointMatrixPanel } from '../../components/security/enforcement/EnforcementPointMatrixPanel';
import { PolicyDistributionPanel } from '../../components/security/enforcement/PolicyDistributionPanel';
import { EnforcementModeGovernancePanel } from '../../components/security/enforcement/EnforcementModeGovernancePanel';
import { ShadowParityDiscrepancyPanel } from '../../components/security/enforcement/ShadowParityDiscrepancyPanel';
import { Phase08ReadinessPanel } from '../../components/security/enforcement/Phase08ReadinessPanel';
import type { EnforcementSectionTab } from '../../types/enforcement.types';

interface EnforcementWorkspaceSectionProps {
  initialTab?: EnforcementSectionTab;
}

const TABS: { id: EnforcementSectionTab; label: string }[] = [
  { id: 'overview', label: 'Overview' },
  { id: 'adapters', label: 'Domain Adapters' },
  { id: 'points', label: 'Coverage Matrix' },
  { id: 'distribution', label: 'Policy Distribution' },
  { id: 'modes', label: 'Mode Governance' },
  { id: 'parity', label: 'Shadow & Parity' },
  { id: 'discrepancies', label: 'Discrepancies' },
  { id: 'readiness', label: 'Phase 08 Gate' },
];

export const EnforcementWorkspaceSection: React.FC<EnforcementWorkspaceSectionProps> = ({
  initialTab = 'overview',
}) => {
  const [activeTab, setActiveTab] = useState<EnforcementSectionTab>(initialTab);
  const [domainFilter, setDomainFilter] = useState('');
  const [tenantId, setTenantId] = useState<string | null>(null);
  const ws = useEnforcementWorkspace(domainFilter, tenantId);

  if (ws.permissionDenied) {
    return (
      <section role="alert" className="rounded-2xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-900">
        <div className="flex items-center gap-2 font-bold">
          <ShieldAlert className="h-5 w-5" aria-hidden="true" />
          Access Denied (403)
        </div>
        <p className="mt-1 text-xs">
          Your current role or tenant membership is not authorized to view distributed policy enforcement diagnostics.
        </p>
      </section>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
        <div>
          <h1 className="text-xl font-bold font-display tracking-tight text-slate-900">
            Distributed Policy Enforcement &amp; Decision-Parity Console
          </h1>
          <p className="mt-1 text-xs text-slate-500">
            Module 40 PDP/PEP, domain adapter registry, policy release propagation, shadow evaluation, and Phase 08 readiness.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <input
            type="text"
            aria-label="Filter by domain ID"
            value={domainFilter}
            onChange={(e) => setDomainFilter(e.target.value)}
            placeholder="Domain filter..."
            className="rounded-xl border border-slate-200 px-3 py-1.5 text-xs text-slate-800"
          />
          <input
            type="text"
            aria-label="Tenant ID scope"
            value={tenantId ?? ''}
            onChange={(e) => setTenantId(e.target.value.trim() || null)}
            placeholder="Tenant ID..."
            className="w-28 rounded-xl border border-slate-200 px-3 py-1.5 text-xs text-slate-800"
          />
          <button
            type="button"
            onClick={() => void ws.refresh()}
            disabled={ws.loading}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50 cursor-pointer"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${ws.loading ? 'animate-spin' : ''}`} aria-hidden="true" />
            Refresh
          </button>
        </div>
      </div>

      {ws.error && (
        <div role="alert" aria-live="polite" className="rounded-xl border border-amber-200 bg-amber-50 p-3.5 text-xs text-amber-900">
          {ws.error}
        </div>
      )}
      {ws.actionNotice && (
        <div role="status" aria-live="polite" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3.5 text-xs text-emerald-900">
          {ws.actionNotice}
        </div>
      )}

      <nav aria-label="Enforcement workspace views" className="flex flex-wrap gap-1.5 rounded-2xl border border-slate-200 bg-white p-2">
        {TABS.map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => setActiveTab(tab.id)}
            className={`rounded-xl px-3 py-1.5 text-xs font-semibold transition-colors cursor-pointer ${
              activeTab === tab.id ? 'bg-blue-600 text-white' : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </nav>

      <EnforcementSummaryCards overview={ws.overview} loading={ws.loading} />

      {(activeTab === 'overview' || activeTab === 'adapters') && (
        <DomainAdapterRegistryPanel
          adapters={ws.adapters}
          busyAction={ws.busyAction}
          onValidate={ws.validateAdapter}
          onSuspend={ws.suspendAdapter}
        />
      )}
      {(activeTab === 'overview' || activeTab === 'points') && (
        <EnforcementPointMatrixPanel points={ws.points} />
      )}
      {(activeTab === 'overview' || activeTab === 'distribution') && (
        <PolicyDistributionPanel
          consumers={ws.consumers}
          busyAction={ws.busyAction}
          onReconcile={ws.reconcileConsumer}
        />
      )}
      {(activeTab === 'overview' || activeTab === 'modes') && (
        <EnforcementModeGovernancePanel
          configs={ws.modeConfigs}
          supportedModes={ws.supportedModes}
          preview={ws.preview}
          busyAction={ws.busyAction}
          onPreview={ws.previewModeTransition}
          onTransition={ws.executeModeTransition}
          onEmergencyRestrict={ws.emergencyRestrict}
        />
      )}
      {(activeTab === 'overview' || activeTab === 'parity' || activeTab === 'discrepancies') && (
        <ShadowParityDiscrepancyPanel
          coverage={ws.parityCoverage}
          comparisons={ws.comparisons}
          discrepancies={ws.discrepancies}
          busyAction={ws.busyAction}
          onReproduce={ws.reproduceComparison}
          onUpdateDiscrepancy={ws.updateDiscrepancy}
        />
      )}
      {(activeTab === 'overview' || activeTab === 'readiness') && (
        <Phase08ReadinessPanel
          report={ws.phase08}
          busyAction={ws.busyAction}
          onRunVerification={ws.runVerification}
        />
      )}
    </div>
  );
};
