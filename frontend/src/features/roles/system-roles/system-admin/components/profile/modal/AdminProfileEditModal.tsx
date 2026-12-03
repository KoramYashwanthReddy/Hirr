import React, { useState, useEffect } from 'react';
import { X, User, Save, Loader2 } from 'lucide-react';
import { AdminProfileData, UpdateAdminProfilePayload } from '../../../types/system-admin-profile.types';
import { ProfileEditFormFields } from './ProfileEditFormFields';

export interface AdminProfileEditModalProps {
  isOpen: boolean;
  onClose: () => void;
  profile: AdminProfileData | null;
  isSaving: boolean;
  onSave: (payload: UpdateAdminProfilePayload) => Promise<void> | void;
}

export const AdminProfileEditModal: React.FC<AdminProfileEditModalProps> = ({
  isOpen,
  onClose,
  profile,
  isSaving,
  onSave,
}) => {
  const [formData, setFormData] = useState<UpdateAdminProfilePayload>({
    name: '', firstName: '', lastName: '', email: '', phone: '',
    title: '', department: '', workLocation: '', timezone: '', employeeId: '', bio: '',
  });

  useEffect(() => {
    if (profile) {
      setFormData({
        name: profile.name || '', firstName: profile.firstName || '', lastName: profile.lastName || '',
        email: profile.email || '', phone: profile.phone || '', title: profile.title || '',
        department: profile.department || '', workLocation: profile.workLocation || '',
        timezone: profile.timezone || '', employeeId: profile.employeeId || '', bio: profile.bio || '',
      });
    }
  }, [profile, isOpen]);

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && isOpen && !isSaving) onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, isSaving, onClose]);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    await onSave(formData);
    onClose();
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="modal-profile-title"
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs overflow-y-auto animate-in fade-in duration-200"
    >
      <div
        className="relative w-full max-w-2xl bg-white rounded-3xl border border-slate-200 shadow-2xl my-8 overflow-hidden animate-in zoom-in-95 duration-200"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between px-6 py-5 border-b border-slate-100 bg-slate-50/60">
          <div className="flex items-center gap-3">
            <div className="p-2.5 rounded-2xl bg-blue-50 text-blue-600 border border-blue-200/80">
              <User className="w-5 h-5" />
            </div>
            <div>
              <h2 id="modal-profile-title" className="text-base font-bold font-display text-slate-900">
                Edit Administrator Profile
              </h2>
              <p className="text-xs text-slate-500">
                Update identity, operational designation, and regional metadata.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={isSaving}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer disabled:opacity-50"
            aria-label="Close dialog"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit}>
          <div className="p-6 max-h-[72vh] overflow-y-auto">
            <ProfileEditFormFields formData={formData} onChange={setFormData} />
          </div>

          <div className="flex items-center justify-end gap-3 px-6 py-4 border-t border-slate-100 bg-slate-50/50">
            <button
              type="button"
              onClick={onClose}
              disabled={isSaving}
              className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-600 hover:bg-slate-100 transition-colors cursor-pointer disabled:opacity-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSaving}
              className="inline-flex items-center gap-2 px-5 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold shadow-xs shadow-blue-600/20 transition-colors cursor-pointer disabled:opacity-60"
            >
              {isSaving ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Save className="w-3.5 h-3.5" />}
              <span>{isSaving ? 'Saving...' : 'Save Changes'}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
