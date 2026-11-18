import React from 'react';
import { Briefcase, Building, Linkedin } from 'lucide-react';
import { RoleActivationPayload } from '../types/onboarding.types';

interface Step2Props {
  formData: RoleActivationPayload;
  onChange: (patch: Partial<RoleActivationPayload>) => void;
}

export const RoleActivationStep2: React.FC<Step2Props> = ({ formData, onChange }) => {
  return (
    <div className="space-y-4">
      <div className="border-b border-slate-100 pb-3">
        <h2 className="text-lg font-bold text-slate-900">2. Professional Profile &amp; Department</h2>
        <p className="text-xs text-slate-500">Configure your title, department, and career details for company directory indexing.</p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Corporate Job Title *</label>
          <div className="relative">
            <Briefcase className="absolute left-3 top-2.5 w-4 h-4 text-slate-400" />
            <input
              type="text"
              required
              value={formData.jobTitle || ''}
              onChange={(e) => onChange({ jobTitle: e.target.value })}
              placeholder="e.g. Senior Talent Lead"
              className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent"
            />
          </div>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Department *</label>
          <div className="relative">
            <Building className="absolute left-3 top-2.5 w-4 h-4 text-slate-400" />
            <input
              type="text"
              required
              value={formData.department || ''}
              onChange={(e) => onChange({ department: e.target.value })}
              placeholder="e.g. Talent Acquisition"
              className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent"
            />
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Years of Experience</label>
          <select
            value={formData.yearsOfExperience || '3-5'}
            onChange={(e) => onChange({ yearsOfExperience: e.target.value })}
            className="w-full px-3 py-2 text-sm rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent bg-white"
          >
            <option value="0-1">0-1 years (Junior / Associate)</option>
            <option value="1-3">1-3 years (Mid-Level)</option>
            <option value="3-5">3-5 years (Experienced)</option>
            <option value="5-10">5-10 years (Senior / Principal)</option>
            <option value="10+">10+ years (Director / VP)</option>
          </select>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">LinkedIn Profile URL</label>
          <div className="relative">
            <Linkedin className="absolute left-3 top-2.5 w-4 h-4 text-slate-400" />
            <input
              type="url"
              value={formData.linkedinUrl || ''}
              onChange={(e) => onChange({ linkedinUrl: e.target.value })}
              placeholder="https://linkedin.com/in/alexandravance"
              className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent"
            />
          </div>
        </div>
      </div>
    </div>
  );
};
