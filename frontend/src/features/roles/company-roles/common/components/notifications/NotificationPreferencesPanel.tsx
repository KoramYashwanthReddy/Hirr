import React, { useEffect, useState } from 'react';
import { Bell, CalendarClock, Check, Mail, RotateCcw, ShieldCheck, Users } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { NotificationPreferences } from '../../api/company-notifications.api';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';

export interface NotificationPreferencesPanelProps {
  preferences: NotificationPreferences | null;
  loading: boolean;
  saving: boolean;
  onSave: (next: NotificationPreferences) => Promise<void>;
}

type BoolPrefKey = Exclude<keyof NotificationPreferences, 'calendarReminderLeadTimeMinutes'>;

interface PrefGroup {
  title: string;
  description: string;
  icon: React.FC<{ className?: string }>;
  items: { key: BoolPrefKey; label: string; hint: string }[];
}

const PREF_GROUPS: PrefGroup[] = [
  {
    title: 'Master Control & Delivery Channels',
    description: 'Global notification switch and delivery channels for your account.',
    icon: Bell,
    items: [
      { key: 'enabled', label: 'Enable Notifications', hint: 'Master switch for all workspace notifications' },
      { key: 'inAppNotificationsEnabled', label: 'In-App Notifications', hint: 'Real-time alerts in the top bar and inbox' },
      { key: 'emailNotificationsEnabled', label: 'Email Notifications', hint: 'Deliver important alerts to your work email' },
    ],
  },
  {
    title: 'Recruitment & Interview Pipeline',
    description: 'Candidate applications, pipeline transitions, and interview schedules.',
    icon: Users,
    items: [
      { key: 'applicationNotificationsEnabled', label: 'New Applications', hint: 'Notify when candidates apply to requisitions' },
      { key: 'applicationStatusNotificationsEnabled', label: 'Pipeline Stage Changes', hint: 'Notify on screening, shortlist, and offer updates' },
      { key: 'interviewNotificationsEnabled', label: 'Interview Scheduling', hint: 'Notify on interview assignments, reschedules, and cancellations' },
      { key: 'interviewReminderNotificationsEnabled', label: 'Interview Reminders', hint: 'Pre-interview reminders before scheduled sessions' },
    ],
  },
  {
    title: 'Calendar & SLA Deadlines',
    description: 'Calendar sync events, reminders, and SLA deadline warnings.',
    icon: CalendarClock,
    items: [
      { key: 'calendarEventNotificationsEnabled', label: 'Calendar Events', hint: 'Notify on calendar sync updates and conflicts' },
      { key: 'calendarReminderNotificationsEnabled', label: 'Calendar Reminders', hint: 'Send timed reminders before calendar events' },
      { key: 'deadlineReminderNotificationsEnabled', label: 'SLA & Task Deadlines', hint: 'Notify before approval or feedback SLA deadlines' },
    ],
  },
  {
    title: 'Organization, Verification & Rewards',
    description: 'Company verification, referral campaigns, and general workspace notices.',
    icon: ShieldCheck,
    items: [
      { key: 'verificationNotificationsEnabled', label: 'Company Verification & Governance', hint: 'Verification status, role changes, and team invitations' },
      { key: 'referralNotificationsEnabled', label: 'Referral Program Updates', hint: 'Referral submissions, campaign status, and payouts' },
      { key: 'creditRewardNotificationsEnabled', label: 'Credits & Rewards', hint: 'Credit wallet and bounty reward ledger updates' },
      { key: 'generalNotificationsEnabled', label: 'General System Notices', hint: 'Platform announcements and operational notices' },
    ],
  },
];

export const NotificationPreferencesPanel: React.FC<NotificationPreferencesPanelProps> = ({
  preferences,
  loading,
  saving,
  onSave,
}) => {
  const [draft, setDraft] = useState<NotificationPreferences | null>(preferences);

  useEffect(() => {
    setDraft(preferences);
  }, [preferences]);

  if (loading) return <CompanyStateBanner variant="loading" title="Loading Notification Preferences" />;
  if (!draft) {
    return (
      <CompanyStateBanner
        variant="empty"
        title="Preferences Unavailable"
        message="Unable to load notification preferences for the current account."
      />
    );
  }

  const toggle = (key: BoolPrefKey) => {
    setDraft((prev) => (prev ? { ...prev, [key]: !prev[key] } : prev));
  };

  return (
    <div className="space-y-5">
      <div className={`${companyRoleStyles.card} flex flex-col sm:flex-row sm:items-center justify-between gap-3`}>
        <div className="flex items-center gap-2.5 text-xs text-[#52525B] dark:text-[#A1A1AA]">
          <Mail className="w-4 h-4 text-[#2563EB] shrink-0" />
          <span>Changes apply immediately to in-app, real-time SSE, and email notification routing.</span>
        </div>
        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            disabled={saving}
            onClick={() => setDraft(preferences)}
            className={companyRoleStyles.secondaryBtn}
          >
            <RotateCcw className="w-3.5 h-3.5" /> Reset
          </button>
          <button
            type="button"
            disabled={saving}
            onClick={() => void onSave(draft)}
            className={companyRoleStyles.primaryBtn}
          >
            <Check className="w-3.5 h-3.5" /> {saving ? 'Saving...' : 'Save Preferences'}
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {PREF_GROUPS.map((group) => {
          const Icon = group.icon;
          return (
            <section key={group.title} className={`${companyRoleStyles.card} space-y-4`}>
              <div className="flex items-start gap-2.5">
                <div className="w-8 h-8 rounded-lg bg-[#2563EB]/10 text-[#2563EB] flex items-center justify-center shrink-0">
                  <Icon className="w-4 h-4" />
                </div>
                <div>
                  <h3 className={companyRoleStyles.sectionTitle}>{group.title}</h3>
                  <p className="text-xs text-[#71717A]">{group.description}</p>
                </div>
              </div>

              <div className="divide-y divide-[#E4E4E7] dark:divide-[#27272A]">
                {group.items.map((item) => {
                  const checked = Boolean(draft[item.key]);
                  return (
                    <div key={item.key} className="py-3 flex items-center justify-between gap-3">
                      <div className="min-w-0">
                        <div className="text-xs font-medium text-[#09090B] dark:text-[#FAFAFA]">{item.label}</div>
                        <div className="text-[11px] text-[#71717A]">{item.hint}</div>
                      </div>
                      <button
                        type="button"
                        role="switch"
                        aria-checked={checked}
                        aria-label={item.label}
                        onClick={() => toggle(item.key)}
                        className={`relative inline-flex h-5 w-9 shrink-0 items-center rounded-full transition-colors cursor-pointer ${
                          checked ? 'bg-[#2563EB]' : 'bg-[#D4D4D8] dark:bg-[#3F3F46]'
                        }`}
                      >
                        <span
                          className={`inline-block h-3.5 w-3.5 transform rounded-full bg-white transition-transform ${
                            checked ? 'translate-x-4' : 'translate-x-1'
                          }`}
                        />
                      </button>
                    </div>
                  );
                })}
              </div>

              {group.title === 'Calendar & SLA Deadlines' && (
                <div className="pt-2 border-t border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between gap-3">
                  <div>
                    <label htmlFor="cal-lead-time" className="text-xs font-medium text-[#09090B] dark:text-[#FAFAFA]">
                      Calendar Reminder Lead Time
                    </label>
                    <p className="text-[11px] text-[#71717A]">Minutes before scheduled event</p>
                  </div>
                  <select
                    id="cal-lead-time"
                    value={draft.calendarReminderLeadTimeMinutes}
                    onChange={(e) =>
                      setDraft((prev) =>
                        prev ? { ...prev, calendarReminderLeadTimeMinutes: Number(e.target.value) } : prev,
                      )
                    }
                    className={`${companyRoleStyles.input} !w-36`}
                  >
                    {[5, 10, 15, 30, 60, 120, 1440].map((m) => (
                      <option key={m} value={m}>
                        {m >= 60 ? `${m / 60} hour${m >= 120 ? 's' : ''}` : `${m} minutes`}
                      </option>
                    ))}
                  </select>
                </div>
              )}
            </section>
          );
        })}
      </div>
    </div>
  );
};
