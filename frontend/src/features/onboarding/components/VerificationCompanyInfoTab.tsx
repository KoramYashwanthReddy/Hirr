import React, { useState, useEffect } from 'react';
import { Save, Building2, CheckCircle2 } from 'lucide-react';
import { VerificationCompanyProfile, VerificationTabKey } from '../types/onboarding.types';
import { VerificationContextGuide } from './VerificationContextGuide';

interface CompanyInfoTabProps {
  profile: VerificationCompanyProfile | null;
  onSave: (data: Partial<VerificationCompanyProfile>) => Promise<void>;
  onNavigateTab?: (tab: VerificationTabKey) => void;
  onOpenGuideModal?: () => void;
}

export const VerificationCompanyInfoTab: React.FC<CompanyInfoTabProps> = ({ profile, onSave, onNavigateTab, onOpenGuideModal }) => {
  const [formData, setFormData] = useState<Partial<VerificationCompanyProfile>>({});
  const [isSaving, setIsSaving] = useState(false);
  const [savedSuccess, setSavedSuccess] = useState(false);

  useEffect(() => {
    if (profile) setFormData(profile);
  }, [profile]);

  const handleChange = (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>) => {
    setFormData((prev) => ({ ...prev, [e.target.name]: e.target.value }));
    setSavedSuccess(false);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsSaving(true);
    await onSave(formData);
    setIsSaving(false);
    setSavedSuccess(true);
  };

  return (
    <div className="space-y-6">
      <VerificationContextGuide
        pageTitle="Registered Corporate Entity Profile"
        purpose="Review and maintain official corporate registration data evaluated against Ministry of Corporate Affairs (MCA) and tax authority records."
        actionRequired="Verify legal entity name, CIN, GSTIN, and business address. Click 'Save Company Details' if updates or amendments are required."
        tip="Ensure your Business Registration Number matches the official Certificate of Incorporation in the Evidence Vault."
        onOpenFullGuide={onOpenGuideModal || (onNavigateTab ? () => onNavigateTab('guide') : undefined)}
      />

      <div className="bg-white rounded-2xl border border-zinc-200 p-6 shadow-xs space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-zinc-100 pb-4">
        <div>
          <span className="text-[10px] font-mono text-zinc-400 uppercase tracking-wider">Company Profile</span>
          <h3 className="text-lg font-bold text-zinc-900 font-display flex items-center gap-2">
            <Building2 size={18} className="text-blue-600" />
            <span>Corporate Entity Information</span>
          </h3>
          <p className="text-xs text-zinc-500">Official business registration details evaluated during verification compliance.</p>
        </div>
      </div>

      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-4 text-xs">
          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Legal Company Name *</label>
            <input
              name="legalName"
              value={formData.legalName || ''}
              onChange={handleChange}
              required
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Display Brand Name</label>
            <input
              name="displayName"
              value={formData.displayName || ''}
              onChange={handleChange}
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Business Registration / CIN *</label>
            <input
              name="businessRegistrationNumber"
              value={formData.businessRegistrationNumber || ''}
              onChange={handleChange}
              required
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Tax Identifier (GSTIN / EIN)</label>
            <input
              name="taxId"
              value={formData.taxId || ''}
              onChange={handleChange}
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Entity Type</label>
            <input
              name="companyType"
              value={formData.companyType || 'Private Limited'}
              onChange={handleChange}
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Industry</label>
            <input
              name="industry"
              value={formData.industry || 'Technology & Software'}
              onChange={handleChange}
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Company Size</label>
            <input
              name="companySize"
              value={formData.companySize || '51-200 employees'}
              onChange={handleChange}
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Website URL</label>
            <input
              name="websiteUrl"
              type="url"
              value={formData.websiteUrl || ''}
              onChange={handleChange}
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Contact Email *</label>
            <input
              name="contactEmail"
              type="email"
              value={formData.contactEmail || ''}
              onChange={handleChange}
              required
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Country *</label>
            <input
              name="country"
              value={formData.country || 'India'}
              onChange={handleChange}
              required
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div className="sm:col-span-2">
            <label className="block font-semibold text-zinc-700 mb-1">City &amp; Region</label>
            <input
              name="city"
              value={formData.city || ''}
              onChange={handleChange}
              placeholder="e.g. Hyderabad, Telangana"
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>

          <div className="sm:col-span-3">
            <label className="block font-semibold text-zinc-700 mb-1">Registered Business Address</label>
            <textarea
              name="businessAddress"
              value={formData.businessAddress || ''}
              onChange={handleChange}
              rows={2}
              className="w-full px-3 py-2 rounded-lg border border-zinc-200 focus:outline-none focus:ring-1 focus:ring-blue-500 text-zinc-900"
            />
          </div>
        </div>

        <div className="flex items-center justify-between pt-3 border-t border-zinc-100">
          {savedSuccess && (
            <span className="text-xs font-semibold text-emerald-600 flex items-center gap-1.5">
              <CheckCircle2 size={14} /> Profile saved successfully.
            </span>
          )}
          <button
            type="submit"
            disabled={isSaving}
            className="ml-auto inline-flex items-center gap-1.5 px-5 py-2 rounded-xl text-xs font-bold text-white bg-zinc-900 hover:bg-zinc-800 disabled:opacity-50 transition-all cursor-pointer shadow-xs"
          >
            <Save size={14} />
            <span>{isSaving ? 'Saving...' : 'Save Company Details'}</span>
          </button>
        </div>
      </form>
    </div>
  </div>
  );
};
