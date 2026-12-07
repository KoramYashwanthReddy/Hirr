import React, { useEffect, useState } from 'react';
import { Save, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import {
  CompanyWorkProfile,
  companyWorkProfileApi,
  UpdateWorkProfilePayload,
} from '../../api/company-work-profile.api';
import { CompanyApiError } from '../../types/company-common.types';

export interface WorkProfileEditModalProps {
  open: boolean;
  profile: CompanyWorkProfile;
  departments: string[];
  onClose: () => void;
  onSaved: (updated: CompanyWorkProfile) => void;
}

export const WorkProfileEditModal: React.FC<WorkProfileEditModalProps> = ({
  open,
  profile,
  departments,
  onClose,
  onSaved,
}) => {
  const [form, setForm] = useState<UpdateWorkProfilePayload>({});
  const [skillsText, setSkillsText] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setForm({
      title: profile.title || '',
      department: profile.department || '',
      workEmail: profile.workEmail || '',
      workPhone: profile.workPhone || '',
      location: profile.location || '',
      timeZone: profile.timeZone || '',
      employmentType: profile.employmentType || '',
      about: profile.about || '',
      linkedinUrl: profile.linkedinUrl || '',
      githubUrl: profile.githubUrl || '',
      websiteUrl: profile.websiteUrl || '',
      experience: profile.experience || '',
      emergencyContactName: profile.emergencyContactName || '',
      emergencyContactPhone: profile.emergencyContactPhone || '',
      emergencyContactRelation: profile.emergencyContactRelation || '',
    });
    setSkillsText((profile.skills || []).join(', '));
    setError(null);
  }, [open, profile]);

  if (!open) return null;

  const setField = <K extends keyof UpdateWorkProfilePayload>(key: K, val: UpdateWorkProfilePayload[K]) => {
    setForm((prev) => ({ ...prev, [key]: val }));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const skills = skillsText.split(',').map((s) => s.trim()).filter(Boolean);
      const updated = await companyWorkProfileApi.updateMyWorkProfile({ ...form, skills });
      onSaved(updated);
      onClose();
    } catch (err) {
      setError((err as CompanyApiError)?.message || 'Failed to save profile settings.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" aria-labelledby="edit-work-profile-title" className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-3xl max-h-[92vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden shadow-2xl">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
          <div>
            <h2 id="edit-work-profile-title" className="font-display text-lg font-semibold">Edit Work Profile Settings</h2>
            <p className="text-xs text-[#71717A]">Update your workspace title, contact channels, bio, skills, and emergency contact.</p>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}><X className="w-4 h-4" /> Close</button>
        </div>

        <form onSubmit={handleSubmit} className="flex-1 overflow-y-auto px-6 py-5 space-y-4">
          {error && <div role="alert" className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700 dark:text-red-300">{error}</div>}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div><label className="block text-xs font-medium mb-1">Job Title</label><input value={form.title || ''} onChange={(e) => setField('title', e.target.value)} className={companyRoleStyles.input} /></div>
            <div>
              <label className="block text-xs font-medium mb-1">Department</label>
              <input list="work-profile-depts" value={form.department || ''} onChange={(e) => setField('department', e.target.value)} className={companyRoleStyles.input} />
              <datalist id="work-profile-depts">{departments.map((d) => <option key={d} value={d} />)}</datalist>
            </div>
            <div><label className="block text-xs font-medium mb-1">Work Email</label><input type="email" value={form.workEmail || ''} onChange={(e) => setField('workEmail', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Work Phone</label><input value={form.workPhone || ''} onChange={(e) => setField('workPhone', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Location</label><input value={form.location || ''} onChange={(e) => setField('location', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Time Zone</label><input value={form.timeZone || ''} onChange={(e) => setField('timeZone', e.target.value)} placeholder="Asia/Kolkata, America/New_York" className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Employment Type</label><input value={form.employmentType || ''} onChange={(e) => setField('employmentType', e.target.value)} placeholder="Full-time" className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Experience Summary</label><input value={form.experience || ''} onChange={(e) => setField('experience', e.target.value)} className={companyRoleStyles.input} /></div>
            <div className="sm:col-span-2"><label className="block text-xs font-medium mb-1">Skills (comma-separated)</label><input value={skillsText} onChange={(e) => setSkillsText(e.target.value)} className={companyRoleStyles.input} /></div>
            <div className="sm:col-span-2"><label className="block text-xs font-medium mb-1">About / Bio</label><textarea rows={3} value={form.about || ''} onChange={(e) => setField('about', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">LinkedIn URL</label><input value={form.linkedinUrl || ''} onChange={(e) => setField('linkedinUrl', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">GitHub URL</label><input value={form.githubUrl || ''} onChange={(e) => setField('githubUrl', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Website URL</label><input value={form.websiteUrl || ''} onChange={(e) => setField('websiteUrl', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Emergency Contact Name</label><input value={form.emergencyContactName || ''} onChange={(e) => setField('emergencyContactName', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Emergency Contact Phone</label><input value={form.emergencyContactPhone || ''} onChange={(e) => setField('emergencyContactPhone', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Emergency Relation</label><input value={form.emergencyContactRelation || ''} onChange={(e) => setField('emergencyContactRelation', e.target.value)} className={companyRoleStyles.input} /></div>
          </div>

          <div className="pt-4 border-t border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-end gap-2">
            <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>Cancel</button>
            <button type="submit" disabled={saving} className={companyRoleStyles.primaryBtn}><Save className="w-4 h-4" /> {saving ? 'Saving...' : 'Save Profile'}</button>
          </div>
        </form>
      </div>
    </div>
  );
};
