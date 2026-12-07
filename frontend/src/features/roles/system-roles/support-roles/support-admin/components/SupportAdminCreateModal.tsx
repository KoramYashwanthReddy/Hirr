import React, { useState } from 'react';
import { supportAdminApi } from '../api/support-admin.api';
import { SupportAdminTab } from '../types/support-admin.types';

interface CreateModalProps {
  mode: SupportAdminTab | null;
  onClose: () => void;
  onSuccess: () => void;
}

export const SupportAdminCreateModal: React.FC<CreateModalProps> = ({ mode, onClose, onSuccess }) => {
  const [name, setName] = useState('');
  const [code, setCode] = useState('');
  const [scopeType, setScopeType] = useState('GLOBAL');
  const [firstRespMin, setFirstRespMin] = useState('30');
  const [resMin, setResMin] = useState('240');
  const [terminal, setTerminal] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!mode) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    let res;
    if (mode === 'teams') {
      res = await supportAdminApi.createTeam({ name: name.trim(), scopeType });
    } else if (mode === 'categories') {
      res = await supportAdminApi.createCategory({ code: code.trim().toUpperCase(), displayName: name.trim(), displayOrder: 1 });
    } else if (mode === 'priorities') {
      res = await supportAdminApi.createPriority({
        code: code.trim().toUpperCase(),
        displayName: name.trim(),
        targetFirstResponseMinutes: Number(firstRespMin),
        targetResolutionMinutes: Number(resMin),
      });
    } else {
      res = await supportAdminApi.createStatus({ code: code.trim().toUpperCase(), displayName: name.trim(), terminal });
    }
    setSaving(false);
    if (res.ok) {
      onSuccess();
      onClose();
    } else {
      setError(res.error || 'Creation failed.');
    }
  };

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label={`Create ${mode}`}>
      <div className="ticket-card" style={{ width: '100%', maxWidth: 460, margin: 'auto' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12, borderBottom: '1px solid #334155', paddingBottom: 8 }}>
          <h3 style={{ margin: 0, fontSize: 16, color: '#34d399' }}>Create {mode.toUpperCase()}</h3>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>
        <form onSubmit={(e) => void handleSubmit(e)} style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          {mode !== 'teams' && (
            <label style={{ fontSize: 11, color: '#94a3b8' }}>
              Code *
              <input type="text" className="ticket-input" style={{ width: '100%', marginTop: 4 }} value={code} onChange={(e) => setCode(e.target.value)} required />
            </label>
          )}
          <label style={{ fontSize: 11, color: '#94a3b8' }}>
            Display Name *
            <input type="text" className="ticket-input" style={{ width: '100%', marginTop: 4 }} value={name} onChange={(e) => setName(e.target.value)} required />
          </label>
          {mode === 'teams' && (
            <label style={{ fontSize: 11, color: '#94a3b8' }}>
              Scope Type
              <select className="ticket-select" style={{ width: '100%', marginTop: 4 }} value={scopeType} onChange={(e) => setScopeType(e.target.value)}>
                <option value="GLOBAL">GLOBAL</option><option value="COMPANY">COMPANY</option><option value="SPECIALIZED">SPECIALIZED</option>
              </select>
            </label>
          )}
          {mode === 'priorities' && (
            <>
              <label style={{ fontSize: 11, color: '#94a3b8' }}>Target First Response (minutes)<input type="number" className="ticket-input" style={{ width: '100%', marginTop: 4 }} value={firstRespMin} onChange={(e) => setFirstRespMin(e.target.value)} required /></label>
              <label style={{ fontSize: 11, color: '#94a3b8' }}>Target Resolution (minutes)<input type="number" className="ticket-input" style={{ width: '100%', marginTop: 4 }} value={resMin} onChange={(e) => setResMin(e.target.value)} required /></label>
            </>
          )}
          {mode === 'lifecycle' && (
            <label style={{ fontSize: 12, color: '#cbd5e1', display: 'flex', alignItems: 'center', gap: 8 }}>
              <input type="checkbox" checked={terminal} onChange={(e) => setTerminal(e.target.checked)} /> Terminal Lifecycle State
            </label>
          )}
          {error && <div style={{ color: '#f87171', fontSize: 12 }}>{error}</div>}
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8, marginTop: 6 }}>
            <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>Cancel</button>
            <button type="submit" className="ticket-btn ticket-btn-primary" disabled={saving} style={{ background: '#059669' }}>
              {saving ? 'Saving...' : 'Create'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
