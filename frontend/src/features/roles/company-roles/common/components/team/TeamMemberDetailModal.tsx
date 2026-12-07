import React, { useEffect, useState } from 'react';
import { KeyRound, Mail, Save, ShieldAlert, UserMinus, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { TeamMemberWorkloadTab } from './TeamMemberWorkloadTab';
import {
  CompanyRoleCode,
  RolePermissionConfig,
  TeamMember,
  TeamMemberDetail,
  UpdateMemberPayload,
} from '../../types/company-team.types';

export interface TeamMemberDetailModalProps {
  memberId: number | null;
  detail: TeamMemberDetail | null;
  loading: boolean;
  roleConfigs: RolePermissionConfig[];
  departments: string[];
  allMembers: TeamMember[];
  onClose: () => void;
  onUpdate: (memberId: number, payload: UpdateMemberPayload) => Promise<void>;
  onDeactivate: (memberId: number) => Promise<void>;
  onSendMessage: (memberId: number, subject: string, message: string) => Promise<void>;
  onSecurityReset: (memberId: number) => Promise<void>;
}

export const TeamMemberDetailModal: React.FC<TeamMemberDetailModalProps> = ({
  memberId,
  detail,
  loading,
  roleConfigs,
  departments,
  allMembers,
  onClose,
  onUpdate,
  onDeactivate,
  onSendMessage,
  onSecurityReset,
}) => {
  const [tab, setTab] = useState<'profile' | 'workload' | 'actions'>('profile');
  const [form, setForm] = useState<UpdateMemberPayload | null>(null);
  const [subject, setSubject] = useState('');
  const [msgBody, setMsgBody] = useState('');
  const [saving, setSaving] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!detail?.role) return;
    setForm({
      role: detail.role,
      department: detail.department || '',
      title: detail.title || '',
      workEmail: detail.workEmail || '',
      employmentType: detail.employmentType || '',
      reportsToMemberId: detail.reportsToMemberId,
      phone: detail.phone || '',
      location: detail.location || '',
      timeZone: detail.timeZone || '',
      about: detail.about || '',
      accessType: detail.accessType || '',
    });
    setFeedback(null);
    setError(null);
  }, [detail]);

  if (memberId === null) return null;

  const isOwner = detail?.role === 'COMPANY_OWNER';
  const managers = allMembers.filter((m) => m.id !== detail?.id && m.status === 'ACTIVE');

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!detail || !form) return;
    setSaving(true);
    setError(null);
    setFeedback(null);
    try {
      await onUpdate(detail.id, form);
      setFeedback('Member profile and role updated.');
    } catch (err) {
      setError((err as { message?: string })?.message || 'Failed to update member.');
    } finally {
      setSaving(false);
    }
  };

  const handleMessage = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!detail || !subject.trim() || !msgBody.trim()) return;
    setSaving(true);
    setError(null);
    try {
      await onSendMessage(detail.id, subject.trim(), msgBody.trim());
      setSubject('');
      setMsgBody('');
      setFeedback('Message dispatched to team member.');
    } catch (err) {
      setError((err as { message?: string })?.message || 'Failed to send message.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-4xl max-h-[92vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between gap-4">
          <div>
            <h2 className="font-display text-lg font-semibold tracking-tight">
              {detail?.name || detail?.email || `Member #${memberId}`}
            </h2>
            <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] font-mono">
              {detail?.email} {detail?.joinedAtFormatted ? `• Joined ${detail.joinedAtFormatted}` : ''}
            </p>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn} aria-label="Close member details">
            <X className="w-4 h-4" /> Close
          </button>
        </div>

        <div className="px-6 pt-3 border-b border-[#E4E4E7] dark:border-[#27272A] flex gap-4 text-xs font-medium">
          {([
            ['profile', 'Profile & Role'],
            ['workload', 'Workload & Activity'],
            ['actions', 'Message & Security'],
          ] as const).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setTab(key)}
              className={`pb-2.5 border-b-2 transition-colors cursor-pointer ${
                tab === key
                  ? 'border-[#2563EB] text-[#2563EB]'
                  : 'border-transparent text-[#52525B] dark:text-[#A1A1AA]'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        <div className="flex-1 overflow-y-auto px-6 py-5 space-y-4">
          {loading && <CompanyStateBanner variant="loading" title="Loading member details" />}
          {feedback && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 dark:text-emerald-300">{feedback}</div>}
          {error && <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700 dark:text-red-300">{error}</div>}

          {!loading && detail && form && tab === 'profile' && (
            <form onSubmit={handleSave} className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-medium mb-1">Role</label>
                  <select
                    disabled={isOwner}
                    value={form.role}
                    onChange={(e) => setForm({ ...form, role: e.target.value as CompanyRoleCode })}
                    className={companyRoleStyles.input}
                  >
                    {isOwner && <option value="COMPANY_OWNER">Company Owner</option>}
                    {roleConfigs.map((cfg) => (
                      <option key={cfg.role} value={cfg.role}>{cfg.roleNameFormatted}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">Department</label>
                  <select
                    value={form.department || ''}
                    onChange={(e) => setForm({ ...form, department: e.target.value })}
                    className={companyRoleStyles.input}
                  >
                    <option value="">General</option>
                    {departments.map((d) => <option key={d} value={d}>{d}</option>)}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">Job Title</label>
                  <input value={form.title || ''} onChange={(e) => setForm({ ...form, title: e.target.value })} className={companyRoleStyles.input} />
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">Reports To</label>
                  <select
                    value={form.reportsToMemberId || ''}
                    onChange={(e) => setForm({ ...form, reportsToMemberId: e.target.value ? Number(e.target.value) : undefined })}
                    className={companyRoleStyles.input}
                  >
                    <option value="">None</option>
                    {managers.map((m) => <option key={m.id} value={m.id}>{m.name || m.email}</option>)}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">Location</label>
                  <input value={form.location || ''} onChange={(e) => setForm({ ...form, location: e.target.value })} className={companyRoleStyles.input} />
                </div>
                <div>
                  <label className="block text-xs font-medium mb-1">Phone</label>
                  <input value={form.phone || ''} onChange={(e) => setForm({ ...form, phone: e.target.value })} className={companyRoleStyles.input} />
                </div>
              </div>
              <div className="flex justify-end">
                <button type="submit" disabled={saving || isOwner} className={companyRoleStyles.primaryBtn}>
                  <Save className="w-4 h-4" /> {saving ? 'Saving...' : 'Save Changes'}
                </button>
              </div>
            </form>
          )}

          {!loading && detail && tab === 'workload' && <TeamMemberWorkloadTab detail={detail} />}

          {!loading && detail && tab === 'actions' && (
            <div className="space-y-5">
              <form onSubmit={handleMessage} className={`${companyRoleStyles.card} space-y-3`}>
                <div className="flex items-center gap-2 text-xs font-semibold">
                  <Mail className="w-4 h-4 text-[#2563EB]" /> Send Direct Message
                </div>
                <input required value={subject} onChange={(e) => setSubject(e.target.value)} placeholder="Subject" className={companyRoleStyles.input} />
                <textarea required rows={3} value={msgBody} onChange={(e) => setMsgBody(e.target.value)} placeholder="Message..." className={companyRoleStyles.input} />
                <button type="submit" disabled={saving} className={companyRoleStyles.primaryBtn}>Send Message</button>
              </form>

              <div className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-3`}>
                <div className="flex items-center gap-2 text-xs">
                  <ShieldAlert className="w-4 h-4 text-amber-600" />
                  <span>Security & Membership Controls</span>
                </div>
                <div className="flex items-center gap-2">
                  <button type="button" disabled={saving} onClick={() => onSecurityReset(detail.id)} className={companyRoleStyles.secondaryBtn}>
                    <KeyRound className="w-3.5 h-3.5" /> Security Reset
                  </button>
                  {!isOwner && (
                    <button
                      type="button"
                      disabled={saving}
                      onClick={async () => { await onDeactivate(detail.id); onClose(); }}
                      className={`${companyRoleStyles.secondaryBtn} text-red-600 dark:text-red-400`}
                    >
                      <UserMinus className="w-3.5 h-3.5" /> Deactivate Member
                    </button>
                  )}
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
