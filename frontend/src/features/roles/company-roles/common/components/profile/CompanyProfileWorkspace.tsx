import React, { useEffect, useState } from 'react';
import { Building2, Edit3, Globe, Palette, RefreshCw, ShieldCheck } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyProfileApi } from '../../api/company-profile.api';
import {
  CompanyProfileData,
  CompanyVerificationSummary,
} from '../../types/company-profile.types';
import { CompanyApiError } from '../../types/company-common.types';
import { CompanyStatGrid, CompanyStateBanner } from '../index';
import { CompanyProfileEditModal } from './CompanyProfileEditModal';
import { CompanyBrandingEditModal } from './CompanyBrandingEditModal';

export const CompanyProfileWorkspace: React.FC = () => {
  const [profile, setProfile] = useState<CompanyProfileData | null>(null);
  const [verification, setVerification] = useState<CompanyVerificationSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<CompanyApiError | null>(null);
  const [editProfileOpen, setEditProfileOpen] = useState(false);
  const [editBrandingOpen, setEditBrandingOpen] = useState(false);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const [p, v] = await Promise.all([
        companyProfileApi.getProfile(),
        companyProfileApi.getVerificationStatus(),
      ]);
      setProfile(p);
      setVerification(v);
    } catch (err) {
      setError(err as CompanyApiError);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { void load(); }, []);

  if (loading && !profile) return <CompanyStateBanner variant="loading" title="Loading Company Profile" />;
  if (error && !profile) {
    return (
      <CompanyStateBanner
        variant={error.status === 403 ? 'forbidden' : 'error'}
        title="Unable to load company profile"
        message={error.message}
        correlationId={error.correlationId}
        onRetry={load}
      />
    );
  }
  if (!profile) return null;

  const socials = [
    ['Website', profile.websiteUrl || profile.website],
    ['LinkedIn', profile.linkedinUrl],
    ['GitHub', profile.githubUrl],
    ['Twitter / X', profile.twitterUrl],
    ['Instagram', profile.instagramUrl],
    ['YouTube', profile.youtubeUrl],
  ].filter(([, url]) => Boolean(url));

  return (
    <div className="space-y-6">
      <section className={`${companyRoleStyles.card} overflow-hidden p-0`}>
        <div
          className="h-28 w-full bg-gradient-to-r from-[#2563EB]/15 to-[#0F172A]/10 dark:from-[#2563EB]/25 dark:to-[#18181B]"
          style={profile.bannerUrl ? { backgroundImage: `url(${profile.bannerUrl})`, backgroundSize: 'cover', backgroundPosition: 'center' } : undefined}
        />
        <div className="p-5 flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-4">
            <div className="w-14 h-14 rounded-xl border border-[#E4E4E7] dark:border-[#27272A] bg-[#FFFFFF] dark:bg-[#18181B] flex items-center justify-center overflow-hidden">
              {profile.logoUrl ? <img src={profile.logoUrl} alt={profile.name} className="w-full h-full object-cover" /> : <Building2 className="w-7 h-7 text-[#2563EB]" />}
            </div>
            <div>
              <div className="flex flex-wrap items-center gap-2">
                <h2 className="font-display text-lg font-bold tracking-tight">{profile.name}</h2>
                {profile.verificationStatus && <span className={companyRoleStyles.badge}>{profile.verificationStatus}</span>}
              </div>
              <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{profile.tagline || profile.legalRegisteredName || profile.domain || 'Enterprise Company Profile'}</p>
            </div>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button type="button" onClick={() => setEditProfileOpen(true)} className={companyRoleStyles.primaryBtn}><Edit3 className="w-4 h-4" /> Edit Profile</button>
            <button type="button" onClick={() => setEditBrandingOpen(true)} className={companyRoleStyles.secondaryBtn}><Palette className="w-4 h-4" /> Branding & Socials</button>
            <button type="button" onClick={load} disabled={loading} className={companyRoleStyles.secondaryBtn}><RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} /></button>
          </div>
        </div>
      </section>

      <CompanyStatGrid
        items={[
          { label: 'Active Jobs', value: profile.activeJobsCount ?? 0, tone: 'blue' },
          { label: 'Total Applications', value: profile.totalApplicationsCount ?? 0 },
          { label: 'Scheduled Interviews', value: profile.scheduledInterviewsCount ?? 0, tone: 'green' },
          { label: 'Team Members', value: profile.teamMembersCount ?? 0 },
        ]}
      />

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <section className={`${companyRoleStyles.card} space-y-3`}>
          <h3 className={companyRoleStyles.sectionTitle}>Organization Overview</h3>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{profile.description || 'No company description added yet.'}</p>
          <div className="grid grid-cols-2 gap-3 text-xs pt-2 border-t border-[#E4E4E7] dark:border-[#27272A]">
            <div><span className="text-[#71717A] block">Industry</span><span className="font-medium">{profile.industry || '—'}</span></div>
            <div><span className="text-[#71717A] block">Company Size</span><span className="font-medium">{profile.companySize || '—'}</span></div>
            <div><span className="text-[#71717A] block">Company Type</span><span className="font-medium">{profile.companyType || '—'}</span></div>
            <div><span className="text-[#71717A] block">Founded</span><span className="font-medium">{profile.foundedYear || profile.foundedOnFormatted || '—'}</span></div>
            <div><span className="text-[#71717A] block">Contact Email</span><span className="font-medium">{profile.email || '—'}</span></div>
            <div><span className="text-[#71717A] block">Phone</span><span className="font-medium">{profile.phone || '—'}</span></div>
          </div>
        </section>

        <section className={`${companyRoleStyles.card} space-y-3`}>
          <h3 className={`${companyRoleStyles.sectionTitle} flex items-center gap-2`}><ShieldCheck className="w-4 h-4 text-[#2563EB]" /> Headquarters & Compliance</h3>
          <div className="grid grid-cols-2 gap-3 text-xs">
            <div><span className="text-[#71717A] block">Legal Name</span><span className="font-medium">{profile.legalRegisteredName || '—'}</span></div>
            <div><span className="text-[#71717A] block">Registration No.</span><span className="font-medium">{profile.businessRegistrationNo || '—'}</span></div>
            <div><span className="text-[#71717A] block">Tax ID / EIN</span><span className="font-medium">{profile.taxIdEin || '—'}</span></div>
            <div><span className="text-[#71717A] block">Headquarters</span><span className="font-medium">{profile.headquarters || [profile.city, profile.state, profile.country].filter(Boolean).join(', ') || '—'}</span></div>
            {verification && (
              <>
                <div><span className="text-[#71717A] block">Domain / Email Check</span><span className="font-medium">{verification.domainMatched ? 'Domain Matched' : 'Pending'} · {verification.emailVerified ? 'Email Verified' : 'Unverified'}</span></div>
                <div><span className="text-[#71717A] block">Risk Assessment</span><span className="font-medium">{verification.riskLevel || 'LOW'} ({verification.riskScore ?? 0})</span></div>
              </>
            )}
          </div>
        </section>
      </div>

      <section className={`${companyRoleStyles.card} flex flex-wrap items-center justify-between gap-4`}>
        <div className="flex flex-wrap items-center gap-3 text-xs">
          <span className="font-medium flex items-center gap-1.5"><Globe className="w-4 h-4 text-[#2563EB]" /> Social Links:</span>
          {socials.length === 0 ? <span className="text-[#71717A]">None configured</span> : socials.map(([label, url]) => (
            <a key={label} href={String(url)} target="_blank" rel="noreferrer" className="px-2.5 py-1 rounded-full border border-[#E4E4E7] dark:border-[#27272A] hover:border-[#2563EB] text-[#2563EB]">
              {label}
            </a>
          ))}
        </div>
        <div className="flex items-center gap-2 text-xs">
          <span className="text-[#71717A]">Brand Palette:</span>
          <span className="w-5 h-5 rounded border border-[#E4E4E7]" style={{ backgroundColor: profile.primaryBrandColor || '#2563EB' }} title={profile.primaryBrandColor || '#2563EB'} />
          <span className="w-5 h-5 rounded border border-[#E4E4E7]" style={{ backgroundColor: profile.secondaryBrandColor || '#0F172A' }} title={profile.secondaryBrandColor || '#0F172A'} />
        </div>
      </section>

      <CompanyProfileEditModal open={editProfileOpen} profile={profile} onClose={() => setEditProfileOpen(false)} onSaved={(u) => setProfile(u)} />
      <CompanyBrandingEditModal open={editBrandingOpen} profile={profile} onClose={() => setEditBrandingOpen(false)} onSaved={() => void load()} />
    </div>
  );
};
