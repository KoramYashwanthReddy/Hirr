import React, { useEffect, useState } from 'react';
import { CheckCircle2, Edit3, RefreshCw, UserCog } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyWorkProfile, companyWorkProfileApi } from '../../api/company-work-profile.api';
import { WorkProfileEditModal } from './WorkProfileEditModal';

export const CompanyProfileSettingsPanel: React.FC = () => {
  const [profile, setProfile] = useState<CompanyWorkProfile | null>(null);
  const [departments, setDepartments] = useState<string[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [editOpen, setEditOpen] = useState(false);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [p, depts] = await Promise.all([
        companyWorkProfileApi.getMyWorkProfile(),
        companyWorkProfileApi.getDepartments(),
      ]);
      setProfile(p);
      setDepartments(depts);
    } catch (err) {
      const e = err as CompanyApiError;
      setError({ status: e?.status || 500, message: e?.message || 'Unable to load profile settings.', correlationId: e?.correlationId });
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, []);

  if (loading && !profile) return <CompanyStateBanner variant="loading" title="Loading Profile Settings" />;
  if (error && !profile) {
    return <CompanyStateBanner variant={error.status === 403 ? 'forbidden' : 'error'} title="Unable to load profile" message={error.message} correlationId={error.correlationId} onRetry={load} />;
  }
  if (!profile) return null;

  return (
    <div className="space-y-6">
      <section className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-4`}>
        <div className="flex items-center gap-3.5">
          <div className="w-12 h-12 rounded-xl bg-[#EFF6FF] dark:bg-[#1E3A8A]/30 flex items-center justify-center text-[#2563EB]">
            <UserCog className="w-6 h-6" />
          </div>
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h2 className="font-display text-base font-semibold">{profile.personalName || profile.personalEmail || 'Profile Settings'}</h2>
              {profile.role && <span className={companyRoleStyles.badge}>{profile.role.replace(/_/g, ' ')}</span>}
            </div>
            <p className="text-xs text-[#71717A] font-mono">{profile.personalEmail} • {profile.companyName}</p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <button type="button" onClick={() => setEditOpen(true)} className={companyRoleStyles.primaryBtn}><Edit3 className="w-4 h-4" /> Edit Profile Settings</button>
          <button type="button" onClick={load} disabled={loading} className={companyRoleStyles.secondaryBtn}><RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} /></button>
        </div>
      </section>

      {feedback && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 flex items-center gap-2"><CheckCircle2 className="w-4 h-4" /> {feedback}</div>}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <section className={`${companyRoleStyles.card} space-y-3`}>
          <h3 className={companyRoleStyles.sectionTitle}>Work Identity & Contact</h3>
          <div className="grid grid-cols-2 gap-3 text-xs">
            <div><span className="text-[#71717A] block">Title</span><span className="font-medium">{profile.title || '—'}</span></div>
            <div><span className="text-[#71717A] block">Department</span><span className="font-medium">{profile.department || '—'}</span></div>
            <div><span className="text-[#71717A] block">Work Email</span><span className="font-medium">{profile.workEmail || profile.personalEmail || '—'}</span></div>
            <div><span className="text-[#71717A] block">Work Phone</span><span className="font-medium">{profile.workPhone || '—'}</span></div>
            <div><span className="text-[#71717A] block">Location</span><span className="font-medium">{profile.location || '—'}</span></div>
            <div><span className="text-[#71717A] block">Time Zone</span><span className="font-medium">{profile.timeZone || '—'}</span></div>
            <div><span className="text-[#71717A] block">Employment Type</span><span className="font-medium">{profile.employmentType || '—'}</span></div>
            <div><span className="text-[#71717A] block">Joined</span><span className="font-medium">{profile.joinedAtFormatted || '—'}</span></div>
          </div>
        </section>

        <section className={`${companyRoleStyles.card} space-y-3`}>
          <h3 className={companyRoleStyles.sectionTitle}>Bio, Skills & Emergency Contact</h3>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{profile.about || 'No bio added yet.'}</p>
          <div className="flex flex-wrap gap-1.5">
            {(profile.skills || []).length === 0 ? <span className="text-xs text-[#71717A]">No skills listed</span> : (profile.skills || []).map((s) => (
              <span key={s} className="px-2 py-0.5 rounded-full text-[11px] bg-[#F4F4F5] dark:bg-[#27272A]">{s}</span>
            ))}
          </div>
          <div className="grid grid-cols-2 gap-3 text-xs pt-2 border-t border-[#E4E4E7] dark:border-[#27272A]">
            <div><span className="text-[#71717A] block">Emergency Contact</span><span className="font-medium">{profile.emergencyContactName || '—'}</span></div>
            <div><span className="text-[#71717A] block">Emergency Phone</span><span className="font-medium">{profile.emergencyContactPhone || '—'}</span></div>
            <div><span className="text-[#71717A] block">LinkedIn</span><span className="font-medium truncate block">{profile.linkedinUrl || '—'}</span></div>
            <div><span className="text-[#71717A] block">GitHub</span><span className="font-medium truncate block">{profile.githubUrl || '—'}</span></div>
          </div>
        </section>
      </div>

      <WorkProfileEditModal
        open={editOpen}
        profile={profile}
        departments={departments}
        onClose={() => setEditOpen(false)}
        onSaved={(updated) => {
          setProfile(updated);
          setFeedback('Profile settings updated successfully.');
        }}
      />
    </div>
  );
};
