import React, { useState } from 'react';
import { X, Flame } from 'lucide-react';
import { MajorIncident } from '../../types/system-admin-support.types';

export interface DeclareIncidentModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: (data: Partial<MajorIncident>) => Promise<void>;
  isSubmitting?: boolean;
}

export const DeclareIncidentModal: React.FC<DeclareIncidentModalProps> = ({
  isOpen,
  onClose,
  onSubmit,
  isSubmitting = false,
}) => {
  const [title, setTitle] = useState('');
  const [severity, setSeverity] = useState<'P1_CRITICAL' | 'P2_MAJOR'>('P1_CRITICAL');
  const [commanderName, setCommanderName] = useState('');
  const [impactedTenants, setImpactedTenants] = useState('5');
  const [affectedServices, setAffectedServices] = useState('Core API Gateway, ATS Webhooks');
  const [rootCauseSummary, setRootCauseSummary] = useState('');

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;
    await onSubmit({
      title,
      severity,
      commanderName: commanderName || 'On-Call Incident Commander',
      impactedEnterpriseTenants: parseInt(impactedTenants, 10) || 1,
      affectedServices: affectedServices.split(',').map((s) => s.trim()).filter(Boolean),
      rootCauseSummary,
    });
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-150">
      <div className="bg-white rounded-3xl border border-rose-200 shadow-2xl w-full max-w-xl overflow-hidden animate-in zoom-in-95 duration-200">
        <div className="px-6 py-4 bg-rose-50 border-b border-rose-200 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-xl bg-rose-600 text-white flex items-center justify-center shadow-xs">
              <Flame className="w-4 h-4 animate-pulse" />
            </div>
            <div>
              <h2 className="text-sm font-bold text-slate-900">Declare Major Incident (P1 / P2)</h2>
              <p className="text-[11px] text-rose-700">Activates war room bridge and alerts executive stakeholders</p>
            </div>
          </div>
          <button type="button" onClick={onClose} className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700">
            <X className="w-5 h-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-6 space-y-4 text-xs">
          <div>
            <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">Incident Title *</label>
            <input
              type="text"
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g. Ingress Gateway SSL Handshake Degradation"
              className="w-full p-2.5 bg-slate-50 border border-slate-200 rounded-xl focus:bg-white focus:ring-2 focus:ring-rose-500/20"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">Severity</label>
              <select
                value={severity}
                onChange={(e) => setSeverity(e.target.value as any)}
                className="w-full p-2 bg-slate-50 border border-slate-200 rounded-xl font-bold text-rose-700"
              >
                <option value="P1_CRITICAL">P1 Critical (Outage)</option>
                <option value="P2_MAJOR">P2 Major (Degraded)</option>
              </select>
            </div>
            <div>
              <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">Incident Commander</label>
              <input
                type="text"
                value={commanderName}
                onChange={(e) => setCommanderName(e.target.value)}
                placeholder="Marcus Vance (Principal SRE)"
                className="w-full p-2 bg-slate-50 border border-slate-200 rounded-xl"
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">Impacted Enterprise Tenants</label>
              <input
                type="number"
                value={impactedTenants}
                onChange={(e) => setImpactedTenants(e.target.value)}
                className="w-full p-2 bg-slate-50 border border-slate-200 rounded-xl font-mono"
              />
            </div>
            <div>
              <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">Affected Services</label>
              <input
                type="text"
                value={affectedServices}
                onChange={(e) => setAffectedServices(e.target.value)}
                placeholder="Comma separated"
                className="w-full p-2 bg-slate-50 border border-slate-200 rounded-xl"
              />
            </div>
          </div>

          <div>
            <label className="block text-[11px] font-bold text-slate-500 uppercase mb-1">Initial Triage Notes</label>
            <textarea
              rows={3}
              value={rootCauseSummary}
              onChange={(e) => setRootCauseSummary(e.target.value)}
              placeholder="Initial symptoms, blast radius, and recovery hypothesis..."
              className="w-full p-2.5 bg-slate-50 border border-slate-200 rounded-xl focus:bg-white focus:ring-2 focus:ring-rose-500/20"
            />
          </div>

          <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2.5">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded-xl text-slate-600 hover:bg-slate-100 font-semibold"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting || !title.trim()}
              className="px-5 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white font-bold transition-all shadow-xs"
            >
              {isSubmitting ? 'Declaring...' : 'Declare & Alert War Room'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
