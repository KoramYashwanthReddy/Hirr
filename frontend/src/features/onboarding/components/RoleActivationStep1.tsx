import React from 'react';
import { User, Phone } from 'lucide-react';
import { RoleActivationPayload } from '../types/onboarding.types';

interface Step1Props {
  formData: RoleActivationPayload;
  onChange: (patch: Partial<RoleActivationPayload>) => void;
}

export const RoleActivationStep1: React.FC<Step1Props> = ({ formData, onChange }) => {
  return (
    <div className="space-y-4">
      <div className="border-b border-slate-100 pb-3">
        <h2 className="text-lg font-bold text-slate-900">1. Identity &amp; Contact Setup</h2>
        <p className="text-xs text-slate-500">Provide your legal name and contact phone for verified enterprise access.</p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">First Name *</label>
          <div className="relative">
            <User className="absolute left-3 top-2.5 w-4 h-4 text-slate-400" />
            <input
              type="text"
              required
              value={formData.firstName}
              onChange={(e) => onChange({ firstName: e.target.value })}
              placeholder="e.g. Alexandra"
              className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent"
            />
          </div>
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 mb-1">Last Name *</label>
          <div className="relative">
            <User className="absolute left-3 top-2.5 w-4 h-4 text-slate-400" />
            <input
              type="text"
              required
              value={formData.lastName}
              onChange={(e) => onChange({ lastName: e.target.value })}
              placeholder="e.g. Vance"
              className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent"
            />
          </div>
        </div>
      </div>

      <div>
        <label className="block text-xs font-semibold text-slate-700 mb-1">Direct Phone Number (Optional)</label>
        <div className="relative">
          <Phone className="absolute left-3 top-2.5 w-4 h-4 text-slate-400" />
          <input
            type="tel"
            value={formData.phone || ''}
            onChange={(e) => onChange({ phone: e.target.value })}
            placeholder="+1 (555) 019-2834"
            className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent"
          />
        </div>
      </div>
    </div>
  );
};
