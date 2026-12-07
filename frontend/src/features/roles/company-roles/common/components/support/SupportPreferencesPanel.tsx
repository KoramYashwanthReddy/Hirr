import React, { useEffect, useState } from 'react';
import { Save } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { SupportPreferences } from '../../types/company-support.types';

export interface SupportPreferencesPanelProps {
  preferences: SupportPreferences | null;
  onSave: (prefs: SupportPreferences) => Promise<void>;
}

export const SupportPreferencesPanel: React.FC<SupportPreferencesPanelProps> = ({ preferences, onSave }) => {
  const [form, setForm] = useState<SupportPreferences | null>(null);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    if (preferences) setForm(preferences);
  }, [preferences]);

  if (!form) return <CompanyStateBanner variant="loading" title="Loading Support Preferences" />;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setSaved(false);
    try {
      await onSave(form);
      setSaved(true);
    } finally {
      setSaving(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} className={`${companyRoleStyles.card} max-w-2xl space-y-4`}>
      <h3 className={companyRoleStyles.sectionTitle}>Support Communication Preferences</h3>
      {saved && <div className="p-2.5 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700">Preferences saved.</div>}
      <div className="space-y-3 text-xs">
        <label className="flex items-center gap-2.5 cursor-pointer">
          <input type="checkbox" checked={form.emailNotificationsEnabled} onChange={(e) => setForm({ ...form, emailNotificationsEnabled: e.target.checked })} />
          <span>Receive email notifications for ticket updates</span>
        </label>
        <label className="flex items-center gap-2.5 cursor-pointer">
          <input type="checkbox" checked={form.inAppNotificationsEnabled} onChange={(e) => setForm({ ...form, inAppNotificationsEnabled: e.target.checked })} />
          <span>Receive in-app notifications for agent replies</span>
        </label>
        <label className="flex items-center gap-2.5 cursor-pointer">
          <input type="checkbox" checked={form.feedbackInvitationsEnabled} onChange={(e) => setForm({ ...form, feedbackInvitationsEnabled: e.target.checked })} />
          <span>Allow post-resolution satisfaction survey invitations</span>
        </label>
        <div>
          <label htmlFor="pref-channel" className="block font-medium mb-1">Preferred Channel</label>
          <input id="pref-channel" type="text" value={form.preferredChannel} onChange={(e) => setForm({ ...form, preferredChannel: e.target.value })} className={companyRoleStyles.input} />
        </div>
      </div>
      <button type="submit" disabled={saving} className={companyRoleStyles.primaryBtn}>
        <Save className="w-4 h-4" /> {saving ? 'Saving...' : 'Save Preferences'}
      </button>
    </form>
  );
};
