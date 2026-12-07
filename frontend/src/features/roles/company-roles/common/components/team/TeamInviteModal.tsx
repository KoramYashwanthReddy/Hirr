import React, { useEffect, useState } from 'react';
import { Mail, Send, Shield, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyRoleCode, InviteMemberPayload, RolePermissionConfig } from '../../types/company-team.types';

export interface TeamInviteModalProps {
  open: boolean;
  roleConfigs: RolePermissionConfig[];
  departments: string[];
  onClose: () => void;
  onSubmit: (payload: InviteMemberPayload) => Promise<void>;
}

export const TeamInviteModal: React.FC<TeamInviteModalProps> = ({
  open,
  roleConfigs,
  departments,
  onClose,
  onSubmit,
}) => {
  const [email, setEmail] = useState('');
  const [fullName, setFullName] = useState('');
  const [role, setRole] = useState<CompanyRoleCode | ''>('');
  const [department, setDepartment] = useState('');
  const [accessType, setAccessType] = useState('');
  const [permissions, setPermissions] = useState<string[]>([]);
  const [expiresInDays, setExpiresInDays] = useState('');
  const [personalMessage, setPersonalMessage] = useState('');
  const [sendEmailNotification, setSendEmailNotification] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const selectedRoleConfig = roleConfigs.find((r) => r.role === role);
  const availablePermissions = selectedRoleConfig?.permissions || [];

  useEffect(() => {
    if (!open) return;
    const initial = roleConfigs.find((r) => r.role === role) || roleConfigs[0];
    if (initial) {
      setRole(initial.role);
      setPermissions(initial.permissions);
    }
    setError(null);
  }, [open, roleConfigs]);

  const handleRoleChange = (nextRole: CompanyRoleCode) => {
    setRole(nextRole);
    const cfg = roleConfigs.find((r) => r.role === nextRole);
    setPermissions(cfg?.permissions || []);
  };

  const togglePermission = (perm: string) => {
    setPermissions((prev) =>
      prev.includes(perm) ? prev.filter((p) => p !== perm) : [...prev, perm]
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!email.trim() || !role) {
      setError('Work email and company role are required.');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await onSubmit({
        email: email.trim(),
        fullName: fullName.trim() || undefined,
        role,
        department: department.trim() || undefined,
        accessType: accessType.trim() || undefined,
        permissions,
        personalMessage: personalMessage.trim() || undefined,
        expiresInDays: expiresInDays ? Number(expiresInDays) : undefined,
        sendEmailNotification,
      });
      setEmail('');
      setFullName('');
      setPersonalMessage('');
      onClose();
    } catch (err) {
      setError((err as { message?: string })?.message || 'Unable to send invitation.');
    } finally {
      setSubmitting(false);
    }
  };

  if (!open) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="invite-modal-title"
      className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4"
    >
      <div className="w-full max-w-3xl max-h-[92vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
          <div>
            <h2 id="invite-modal-title" className="font-display text-lg font-semibold tracking-tight">
              Invite Team Member
            </h2>
            <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] mt-0.5">
              Assign a company role, department, and scoped permissions before sending an invitation.
            </p>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn} aria-label="Close modal">
            <X className="w-4 h-4" /> Close
          </button>
        </div>

        <form onSubmit={handleSubmit} className="flex-1 overflow-y-auto px-6 py-5 space-y-5">
          {error && (
            <div className="p-3 rounded-lg border border-red-300 dark:border-red-900 bg-red-50 dark:bg-red-950/30 text-xs text-red-700 dark:text-red-300">
              {error}
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label htmlFor="inv-email" className="block text-xs font-medium mb-1.5">
                Work Email <span className="text-red-500">*</span>
              </label>
              <input id="inv-email" type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="colleague@company.com" className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="inv-name" className="block text-xs font-medium mb-1.5">Full Name</label>
              <input id="inv-name" type="text" value={fullName} onChange={(e) => setFullName(e.target.value)} placeholder="Optional display name" className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="inv-role" className="block text-xs font-medium mb-1.5">Company Role</label>
              <select id="inv-role" value={role} onChange={(e) => handleRoleChange(e.target.value as CompanyRoleCode)} className={companyRoleStyles.input}>
                {roleConfigs.map((cfg) => <option key={cfg.role} value={cfg.role}>{cfg.roleNameFormatted}</option>)}
              </select>
            </div>
            <div>
              <label htmlFor="inv-dept" className="block text-xs font-medium mb-1.5">Department</label>
              <select id="inv-dept" value={department} onChange={(e) => setDepartment(e.target.value)} className={companyRoleStyles.input}>
                <option value="">General</option>
                {departments.map((d) => <option key={d} value={d}>{d}</option>)}
              </select>
            </div>
            <div>
              <label htmlFor="inv-access" className="block text-xs font-medium mb-1.5">Access Level (optional)</label>
              <input id="inv-access" type="text" value={accessType} onChange={(e) => setAccessType(e.target.value)} placeholder="Defaults to role policy" className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="inv-expiry" className="block text-xs font-medium mb-1.5">Expiry Days (optional)</label>
              <input id="inv-expiry" type="number" min={1} max={90} value={expiresInDays} onChange={(e) => setExpiresInDays(e.target.value)} placeholder="Server default" className={companyRoleStyles.input} />
            </div>
          </div>

          {availablePermissions.length > 0 && (
            <div className="p-4 rounded-xl border border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#18181B]">
              <div className="flex items-center gap-2 text-xs font-semibold mb-2.5">
                <Shield className="w-3.5 h-3.5 text-[#2563EB]" />
                <span>Role Permissions ({permissions.length}/{availablePermissions.length} selected)</span>
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                {availablePermissions.map((perm) => (
                  <label key={perm} className="flex items-center gap-2 text-xs cursor-pointer">
                    <input
                      type="checkbox"
                      checked={permissions.includes(perm)}
                      onChange={() => togglePermission(perm)}
                      className="rounded border-[#E4E4E7] text-[#2563EB] focus:ring-[#2563EB]"
                    />
                    <span className="font-mono text-[11px]">{perm}</span>
                  </label>
                ))}
              </div>
            </div>
          )}

          <div>
            <label htmlFor="inv-msg" className="block text-xs font-medium mb-1.5">Personal Message</label>
            <textarea
              id="inv-msg"
              rows={2}
              value={personalMessage}
              onChange={(e) => setPersonalMessage(e.target.value)}
              placeholder="Optional welcome note included in the invitation email..."
              className={companyRoleStyles.input}
            />
          </div>

          <label className="flex items-center gap-2 text-xs cursor-pointer">
            <input
              type="checkbox"
              checked={sendEmailNotification}
              onChange={(e) => setSendEmailNotification(e.target.checked)}
              className="rounded border-[#E4E4E7] text-[#2563EB]"
            />
            <Mail className="w-3.5 h-3.5 text-[#52525B]" />
            <span>Send email invitation immediately</span>
          </label>

          <div className="pt-4 border-t border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between gap-3">
            <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>
              Close
            </button>
            <button type="submit" disabled={submitting} className={companyRoleStyles.primaryBtn}>
              <Send className="w-4 h-4" />
              {submitting ? 'Sending...' : 'Send Invitation'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
