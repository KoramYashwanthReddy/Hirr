import React, { useEffect, useState } from 'react';
import { CheckCircle2, Save, ShieldCheck } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { TaxProfile, TaxProfileUpdatePayload } from '../../types/company-billing.types';

export interface TaxCompliancePanelProps {
  profile: TaxProfile | null;
  onSave: (payload: TaxProfileUpdatePayload) => Promise<void>;
  onVerify: () => Promise<void>;
}

export const TaxCompliancePanel: React.FC<TaxCompliancePanelProps> = ({ profile, onSave, onVerify }) => {
  const [form, setForm] = useState<TaxProfileUpdatePayload>({
    legalName: '',
    countryCode: '',
    stateRegionCode: '',
    city: '',
    postalCode: '',
    addressLine1: '',
    taxId: '',
    taxIdType: '',
  });
  const [saving, setSaving] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!profile) return;
    setForm({
      legalName: profile.legalName || '',
      countryCode: profile.countryCode || '',
      stateRegionCode: profile.stateRegionCode || '',
      city: profile.city || '',
      postalCode: profile.postalCode || '',
      addressLine1: profile.addressLine1 || '',
      taxId: '',
      taxIdType: profile.taxIdType || '',
    });
  }, [profile]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setFeedback(null);
    setError(null);
    try {
      await onSave(form);
      setFeedback('Tax profile saved.');
    } catch (err) {
      setError((err as { message?: string })?.message || 'Unable to update tax profile.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} className={`${companyRoleStyles.card} space-y-5`}>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h3 className={companyRoleStyles.sectionTitle}>Company Tax & Compliance Profile</h3>
          <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">
            Status: <strong>{profile?.taxRegistrationStatus || 'UNVERIFIED'}</strong>
            {profile?.maskedTaxId ? ` • Tax ID: ${profile.maskedTaxId}` : ''}
          </p>
        </div>
        <button
          type="button"
          disabled={saving}
          onClick={async () => {
            setSaving(true);
            setFeedback(null);
            setError(null);
            try {
              await onVerify();
              setFeedback('Tax registration verification triggered.');
            } catch (err) {
              setError((err as { message?: string })?.message || 'Unable to verify tax registration.');
            } finally {
              setSaving(false);
            }
          }}
          className={companyRoleStyles.secondaryBtn}
        >
          <ShieldCheck className="w-4 h-4 text-[#2563EB]" /> Verify Tax ID
        </button>
      </div>

      {feedback && <div className="p-3 rounded-lg border border-emerald-200 bg-emerald-50 dark:bg-emerald-950/30 text-xs text-emerald-700 flex items-center gap-2"><CheckCircle2 className="w-4 h-4" /> {feedback}</div>}
      {error && <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700">{error}</div>}

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="block text-xs font-medium mb-1">Registered Legal Name *</label>
          <input required value={form.legalName} onChange={(e) => setForm({ ...form, legalName: e.target.value })} className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Country Code (ISO-2) *</label>
          <input required maxLength={2} value={form.countryCode} onChange={(e) => setForm({ ...form, countryCode: e.target.value.toUpperCase() })} placeholder="US / IN / GB" className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Tax ID (GSTIN / VAT / EIN)</label>
          <input value={form.taxId || ''} onChange={(e) => setForm({ ...form, taxId: e.target.value })} placeholder={profile?.maskedTaxId || 'Enter tax registration number'} className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Tax ID Type</label>
          <input value={form.taxIdType || ''} onChange={(e) => setForm({ ...form, taxIdType: e.target.value })} placeholder="GSTIN / VAT / EIN" className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">State / Region</label>
          <input value={form.stateRegionCode || ''} onChange={(e) => setForm({ ...form, stateRegionCode: e.target.value })} className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">City</label>
          <input value={form.city || ''} onChange={(e) => setForm({ ...form, city: e.target.value })} className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Postal / ZIP Code</label>
          <input value={form.postalCode || ''} onChange={(e) => setForm({ ...form, postalCode: e.target.value })} className={companyRoleStyles.input} />
        </div>
        <div>
          <label className="block text-xs font-medium mb-1">Registered Billing Address</label>
          <input value={form.addressLine1 || ''} onChange={(e) => setForm({ ...form, addressLine1: e.target.value })} className={companyRoleStyles.input} />
        </div>
      </div>

      <div className="flex justify-end">
        <button type="submit" disabled={saving} className={companyRoleStyles.primaryBtn}>
          <Save className="w-4 h-4" /> {saving ? 'Saving...' : 'Save Tax Profile'}
        </button>
      </div>
    </form>
  );
};
