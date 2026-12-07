import React, { useEffect, useState } from 'react';
import { Save, Trash2, Upload, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyProfileApi } from '../../api/company-profile.api';
import { CompanyProfileData } from '../../types/company-profile.types';
import { CompanyApiError } from '../../types/company-common.types';

export interface CompanyBrandingEditModalProps {
  open: boolean;
  profile: CompanyProfileData;
  onClose: () => void;
  onSaved: () => void;
}

export const CompanyBrandingEditModal: React.FC<CompanyBrandingEditModalProps> = ({
  open,
  profile,
  onClose,
  onSaved,
}) => {
  const [primaryColor, setPrimaryColor] = useState('#2563EB');
  const [secondaryColor, setSecondaryColor] = useState('#0F172A');
  const [linkedinUrl, setLinkedinUrl] = useState('');
  const [twitterUrl, setTwitterUrl] = useState('');
  const [githubUrl, setGithubUrl] = useState('');
  const [websiteUrl, setWebsiteUrl] = useState('');
  const [instagramUrl, setInstagramUrl] = useState('');
  const [youtubeUrl, setYoutubeUrl] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setPrimaryColor(profile.primaryBrandColor || '#2563EB');
    setSecondaryColor(profile.secondaryBrandColor || '#0F172A');
    setLinkedinUrl(profile.linkedinUrl || '');
    setTwitterUrl(profile.twitterUrl || '');
    setGithubUrl(profile.githubUrl || '');
    setWebsiteUrl(profile.websiteUrl || profile.website || '');
    setInstagramUrl(profile.instagramUrl || '');
    setYoutubeUrl(profile.youtubeUrl || '');
    setError(null);
  }, [open, profile]);

  if (!open) return null;

  const handleAssetUpload = async (kind: 'logo' | 'banner', e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setBusy(true);
    setError(null);
    try {
      await companyProfileApi.uploadBrandingAsset(kind, file);
      onSaved();
    } catch (err) {
      setError((err as CompanyApiError)?.message || `Failed to upload ${kind}.`);
    } finally {
      setBusy(false);
    }
  };

  const handleAssetDelete = async (kind: 'logo' | 'banner') => {
    setBusy(true);
    try {
      await companyProfileApi.deleteBrandingAsset(kind);
      onSaved();
    } catch (err) {
      setError((err as CompanyApiError)?.message || `Failed to remove ${kind}.`);
    } finally {
      setBusy(false);
    }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await companyProfileApi.updateBranding({
        primaryBrandColor: primaryColor,
        secondaryBrandColor: secondaryColor,
        linkedinUrl: linkedinUrl.trim() || undefined,
        twitterUrl: twitterUrl.trim() || undefined,
        githubUrl: githubUrl.trim() || undefined,
        websiteUrl: websiteUrl.trim() || undefined,
        instagramUrl: instagramUrl.trim() || undefined,
        youtubeUrl: youtubeUrl.trim() || undefined,
      });
      onSaved();
      onClose();
    } catch (err) {
      setError((err as CompanyApiError)?.message || 'Failed to update branding.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" aria-labelledby="edit-branding-title" className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-2xl max-h-[92vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden shadow-2xl">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
          <div>
            <h2 id="edit-branding-title" className="font-display text-lg font-semibold">Branding & Social Presence</h2>
            <p className="text-xs text-[#71717A]">Upload company logo, cover banner, brand palette, and social profiles.</p>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}><X className="w-4 h-4" /> Close</button>
        </div>

        <form onSubmit={handleSave} className="flex-1 overflow-y-auto px-6 py-5 space-y-5">
          {error && <div role="alert" className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700 dark:text-red-300">{error}</div>}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div className="p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] space-y-2">
              <div className="text-xs font-medium">Company Logo</div>
              <div className="flex items-center gap-2">
                <label className={`${companyRoleStyles.secondaryBtn} text-xs`}>
                  <Upload className="w-3.5 h-3.5" /> Upload Logo
                  <input type="file" accept="image/*" disabled={busy} onChange={(e) => handleAssetUpload('logo', e)} className="hidden" />
                </label>
                {profile.logoUrl && (
                  <button type="button" disabled={busy} onClick={() => handleAssetDelete('logo')} className="text-xs text-red-600 inline-flex items-center gap-1"><Trash2 className="w-3.5 h-3.5" /> Remove</button>
                )}
              </div>
            </div>
            <div className="p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] space-y-2">
              <div className="text-xs font-medium">Cover Banner</div>
              <div className="flex items-center gap-2">
                <label className={`${companyRoleStyles.secondaryBtn} text-xs`}>
                  <Upload className="w-3.5 h-3.5" /> Upload Banner
                  <input type="file" accept="image/*" disabled={busy} onChange={(e) => handleAssetUpload('banner', e)} className="hidden" />
                </label>
                {profile.bannerUrl && (
                  <button type="button" disabled={busy} onClick={() => handleAssetDelete('banner')} className="text-xs text-red-600 inline-flex items-center gap-1"><Trash2 className="w-3.5 h-3.5" /> Remove</button>
                )}
              </div>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div><label className="block text-xs font-medium mb-1">Primary Brand Color</label><input value={primaryColor} onChange={(e) => setPrimaryColor(e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Secondary Brand Color</label><input value={secondaryColor} onChange={(e) => setSecondaryColor(e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Website URL</label><input value={websiteUrl} onChange={(e) => setWebsiteUrl(e.target.value)} placeholder="https://..." className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">LinkedIn URL</label><input value={linkedinUrl} onChange={(e) => setLinkedinUrl(e.target.value)} placeholder="https://linkedin.com/company/..." className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">GitHub URL</label><input value={githubUrl} onChange={(e) => setGithubUrl(e.target.value)} placeholder="https://github.com/..." className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Twitter / X URL</label><input value={twitterUrl} onChange={(e) => setTwitterUrl(e.target.value)} placeholder="https://x.com/..." className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Instagram URL</label><input value={instagramUrl} onChange={(e) => setInstagramUrl(e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">YouTube URL</label><input value={youtubeUrl} onChange={(e) => setYoutubeUrl(e.target.value)} className={companyRoleStyles.input} /></div>
          </div>

          <div className="pt-4 border-t border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-end gap-2">
            <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>Cancel</button>
            <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}><Save className="w-4 h-4" /> {busy ? 'Saving...' : 'Save Branding'}</button>
          </div>
        </form>
      </div>
    </div>
  );
};
