import React, { useEffect, useState } from 'react';
import { Save, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyProfileApi } from '../../api/company-profile.api';
import { CompanyProfileData, UpdateCompanyProfilePayload } from '../../types/company-profile.types';
import { CompanyApiError } from '../../types/company-common.types';

export interface CompanyProfileEditModalProps {
  open: boolean;
  profile: CompanyProfileData;
  onClose: () => void;
  onSaved: (updated: CompanyProfileData) => void;
}

export const CompanyProfileEditModal: React.FC<CompanyProfileEditModalProps> = ({
  open,
  profile,
  onClose,
  onSaved,
}) => {
  const [form, setForm] = useState<UpdateCompanyProfilePayload>({});
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setForm({
      name: profile.name || '',
      legalRegisteredName: profile.legalRegisteredName || '',
      tagline: profile.tagline || '',
      description: profile.description || '',
      industry: profile.industry || '',
      companySize: profile.companySize || '',
      companyType: profile.companyType || '',
      foundedYear: profile.foundedYear,
      website: profile.website || '',
      email: profile.email || '',
      phone: profile.phone || '',
      address: profile.address || '',
      city: profile.city || '',
      state: profile.state || '',
      country: profile.country || '',
      postalCode: profile.postalCode || '',
      businessRegistrationNo: profile.businessRegistrationNo || '',
      taxIdEin: profile.taxIdEin || '',
    });
    setError(null);
  }, [open, profile]);

  if (!open) return null;

  const setField = <K extends keyof UpdateCompanyProfilePayload>(key: K, val: UpdateCompanyProfilePayload[K]) => {
    setForm((prev) => ({ ...prev, [key]: val }));
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const updated = await companyProfileApi.updateProfile(form);
      onSaved(updated);
      onClose();
    } catch (err) {
      setError((err as CompanyApiError)?.message || 'Failed to update company profile.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" aria-labelledby="edit-company-title" className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-3xl max-h-[92vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden shadow-2xl">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
          <div>
            <h2 id="edit-company-title" className="font-display text-lg font-semibold">Edit Company Profile</h2>
            <p className="text-xs text-[#71717A]">Update organization identity, headquarters, and legal details.</p>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}><X className="w-4 h-4" /> Close</button>
        </div>

        <form onSubmit={handleSubmit} className="flex-1 overflow-y-auto px-6 py-5 space-y-4">
          {error && <div role="alert" className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700 dark:text-red-300">{error}</div>}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div><label className="block text-xs font-medium mb-1">Company Name</label><input maxLength={255} value={form.name || ''} onChange={(e) => setField('name', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Legal Registered Name</label><input maxLength={255} value={form.legalRegisteredName || ''} onChange={(e) => setField('legalRegisteredName', e.target.value)} className={companyRoleStyles.input} /></div>
            <div className="sm:col-span-2"><label className="block text-xs font-medium mb-1">Tagline</label><input maxLength={500} value={form.tagline || ''} onChange={(e) => setField('tagline', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Industry</label><input value={form.industry || ''} onChange={(e) => setField('industry', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Company Size</label><input value={form.companySize || ''} onChange={(e) => setField('companySize', e.target.value)} placeholder="e.g. 51-200 employees" className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Company Type</label><input value={form.companyType || ''} onChange={(e) => setField('companyType', e.target.value)} placeholder="e.g. Private, Public" className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Founded Year</label><input type="number" min={1800} max={2100} value={form.foundedYear ?? ''} onChange={(e) => setField('foundedYear', e.target.value ? Number(e.target.value) : undefined)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Website</label><input value={form.website || ''} onChange={(e) => setField('website', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Contact Email</label><input type="email" value={form.email || ''} onChange={(e) => setField('email', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Phone</label><input maxLength={30} value={form.phone || ''} onChange={(e) => setField('phone', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Registration No.</label><input value={form.businessRegistrationNo || ''} onChange={(e) => setField('businessRegistrationNo', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Tax ID / EIN</label><input value={form.taxIdEin || ''} onChange={(e) => setField('taxIdEin', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Address</label><input value={form.address || ''} onChange={(e) => setField('address', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">City</label><input value={form.city || ''} onChange={(e) => setField('city', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">State</label><input value={form.state || ''} onChange={(e) => setField('state', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Country</label><input value={form.country || ''} onChange={(e) => setField('country', e.target.value)} className={companyRoleStyles.input} /></div>
            <div><label className="block text-xs font-medium mb-1">Postal Code</label><input value={form.postalCode || ''} onChange={(e) => setField('postalCode', e.target.value)} className={companyRoleStyles.input} /></div>
            <div className="sm:col-span-2"><label className="block text-xs font-medium mb-1">Description</label><textarea rows={3} maxLength={2000} value={form.description || ''} onChange={(e) => setField('description', e.target.value)} className={companyRoleStyles.input} /></div>
          </div>

          <div className="pt-4 border-t border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-end gap-2">
            <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>Cancel</button>
            <button type="submit" disabled={saving} className={companyRoleStyles.primaryBtn}><Save className="w-4 h-4" /> {saving ? 'Saving...' : 'Save Changes'}</button>
          </div>
        </form>
      </div>
    </div>
  );
};
