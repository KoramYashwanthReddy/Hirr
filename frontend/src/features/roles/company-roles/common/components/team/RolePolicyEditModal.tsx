import React, { useMemo, useState } from 'react';
import { Check, Search, Shield, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { RolePermissionConfig, UpdateRolePermissionsPayload } from '../../types/company-team.types';
import { formatPermissionLabel } from './RolePermissionMatrix';

export interface RolePolicyEditModalProps {
  config: RolePermissionConfig;
  allKnownPermissions: string[];
  onClose: () => void;
  onSave: (role: string, payload: UpdateRolePermissionsPayload) => Promise<void>;
}

export const RolePolicyEditModal: React.FC<RolePolicyEditModalProps> = ({
  config,
  allKnownPermissions,
  onClose,
  onSave,
}) => {
  const [scopeInput, setScopeInput] = useState(config.accessScope || '');
  const [selected, setSelected] = useState<string[]>(config.permissions || []);
  const [search, setSearch] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const filteredPerms = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return allKnownPermissions;
    return allKnownPermissions.filter(
      (p) => p.toLowerCase().includes(q) || formatPermissionLabel(p).toLowerCase().includes(q),
    );
  }, [allKnownPermissions, search]);

  const toggle = (perm: string) => {
    setSelected((prev) => (prev.includes(perm) ? prev.filter((p) => p !== perm) : [...prev, perm]));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    setError(null);
    try {
      await onSave(config.role, {
        role: config.role,
        accessScopeDescription: scopeInput.trim(),
        permissions: selected,
      });
      onClose();
    } catch (err) {
      setError((err as { message?: string })?.message || 'Failed to update role policy.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4" role="dialog" aria-modal="true" aria-labelledby="role-policy-modal-title">
      <div className="w-full max-w-2xl rounded-2xl border border-[#E4E4E7] dark:border-[#27272A] bg-white dark:bg-[#121215] p-6 space-y-4 max-h-[90vh] overflow-y-auto">
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-lg bg-[#2563EB]/10 text-[#2563EB] flex items-center justify-center">
              <Shield className="w-4 h-4" />
            </div>
            <div>
              <h2 id="role-policy-modal-title" className={companyRoleStyles.sectionTitle}>
                Configure {config.roleNameFormatted}
              </h2>
              <p className="text-xs text-[#71717A]">{selected.length} of {allKnownPermissions.length} capabilities enabled</p>
            </div>
          </div>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-1 rounded-lg text-[#71717A] hover:text-[#09090B] cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        {error && <div role="alert" className="rounded-lg bg-red-50 border border-red-200 p-3 text-xs text-red-700">{error}</div>}

        <form onSubmit={handleSubmit} className="space-y-4 text-xs">
          <div>
            <label htmlFor="role-scope-input" className="block font-medium mb-1">Access Scope Description</label>
            <input
              id="role-scope-input"
              required
              value={scopeInput}
              onChange={(e) => setScopeInput(e.target.value)}
              placeholder="Describe role boundary and responsibilities..."
              className={companyRoleStyles.input}
            />
          </div>

          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
            <div className="relative flex-1">
              <Search className="w-3.5 h-3.5 text-[#71717A] absolute left-3 top-2.5" />
              <input
                type="search"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Filter capabilities..."
                aria-label="Filter capabilities"
                className={`${companyRoleStyles.input} pl-8`}
              />
            </div>
            <div className="flex items-center gap-2">
              <button type="button" onClick={() => setSelected(allKnownPermissions)} className={companyRoleStyles.secondaryBtn}>Select All</button>
              <button type="button" onClick={() => setSelected([])} className={companyRoleStyles.secondaryBtn}>Clear</button>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 max-h-64 overflow-y-auto pr-1">
            {filteredPerms.map((perm) => {
              const checked = selected.includes(perm);
              return (
                <label
                  key={perm}
                  className={`flex items-start gap-2.5 p-2.5 rounded-lg border cursor-pointer transition-colors ${
                    checked
                      ? 'border-[#2563EB] bg-blue-50/50 dark:bg-blue-950/20'
                      : 'border-[#E4E4E7] dark:border-[#27272A]'
                  }`}
                >
                  <input type="checkbox" checked={checked} onChange={() => toggle(perm)} className="mt-0.5 accent-[#2563EB]" />
                  <div className="min-w-0">
                    <div className="font-medium text-[#09090B] dark:text-[#FAFAFA]">{formatPermissionLabel(perm)}</div>
                    <div className="font-mono text-[10px] text-[#71717A] truncate">{perm}</div>
                  </div>
                </label>
              );
            })}
          </div>

          <div className="flex justify-end gap-2 pt-2 border-t border-[#E4E4E7] dark:border-[#27272A]">
            <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>Cancel</button>
            <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}>
              <Check className="w-3.5 h-3.5" /> {busy ? 'Saving...' : 'Save Role Policy'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
