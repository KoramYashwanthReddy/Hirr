import React from 'react';
import { Mail, Phone, Building, MapPin, Clock, IdCard, CheckCircle2 } from 'lucide-react';
import { UpdateAdminProfilePayload } from '../../../types/system-admin-profile.types';

export interface ProfileEditFormFieldsProps {
  formData: UpdateAdminProfilePayload;
  onChange: (data: UpdateAdminProfilePayload) => void;
}

export const ProfileEditFormFields: React.FC<ProfileEditFormFieldsProps> = ({
  formData,
  onChange,
}) => {
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Display Name *</label>
          <input
            type="text"
            required
            value={formData.name}
            onChange={(e) => onChange({ ...formData, name: e.target.value })}
            placeholder="e.g. Koram Yashwanth Reddy"
            className="w-full px-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
          />
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Root Admin Email</label>
          <div className="relative">
            <input
              type="email"
              disabled
              value={formData.email}
              className="w-full pl-9 pr-24 py-2 rounded-xl text-xs border border-slate-200 bg-slate-100/90 text-slate-500 font-mono"
            />
            <Mail className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <span className="absolute right-2 top-1/2 -translate-y-1/2 inline-flex items-center gap-1 text-[10px] font-mono font-bold text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded border border-emerald-200">
              <CheckCircle2 className="w-3 h-3" />
              Verified
            </span>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">First Name</label>
          <input
            type="text"
            value={formData.firstName || ''}
            onChange={(e) => onChange({ ...formData, firstName: e.target.value })}
            className="w-full px-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
          />
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Last Name</label>
          <input
            type="text"
            value={formData.lastName || ''}
            onChange={(e) => onChange({ ...formData, lastName: e.target.value })}
            className="w-full px-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
          />
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Official Title</label>
          <input
            type="text"
            value={formData.title || ''}
            onChange={(e) => onChange({ ...formData, title: e.target.value })}
            placeholder="e.g. Lead Platform Infrastructure Architect"
            className="w-full px-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
          />
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Department</label>
          <div className="relative">
            <input
              type="text"
              value={formData.department || ''}
              onChange={(e) => onChange({ ...formData, department: e.target.value })}
              className="w-full pl-9 pr-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
            />
            <Building className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Secure Contact Phone</label>
          <div className="relative">
            <input
              type="tel"
              value={formData.phone || ''}
              onChange={(e) => onChange({ ...formData, phone: e.target.value })}
              placeholder="e.g. +1 (555) 000-0000"
              className="w-full pl-9 pr-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
            />
            <Phone className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          </div>
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Work Location & Region</label>
          <div className="relative">
            <input
              type="text"
              value={formData.workLocation || ''}
              onChange={(e) => onChange({ ...formData, workLocation: e.target.value })}
              className="w-full pl-9 pr-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
            />
            <MapPin className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Admin Timezone</label>
          <div className="relative">
            <input
              type="text"
              value={formData.timezone || ''}
              onChange={(e) => onChange({ ...formData, timezone: e.target.value })}
              className="w-full pl-9 pr-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium"
            />
            <Clock className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          </div>
        </div>
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Employee / Operator ID</label>
          <div className="relative">
            <input
              type="text"
              value={formData.employeeId || ''}
              onChange={(e) => onChange({ ...formData, employeeId: e.target.value })}
              className="w-full pl-9 pr-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-mono font-medium"
            />
            <IdCard className="w-4 h-4 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          </div>
        </div>
      </div>

      <div>
        <label className="block text-xs font-semibold text-slate-700 mb-1">Operator Bio & Scope of Authority</label>
        <textarea
          rows={3}
          value={formData.bio || ''}
          onChange={(e) => onChange({ ...formData, bio: e.target.value })}
          placeholder="Brief summary of administrative scope and operational focus..."
          className="w-full px-3 py-2 rounded-xl text-xs border border-slate-200 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-600 font-medium resize-none"
        />
      </div>
    </div>
  );
};
