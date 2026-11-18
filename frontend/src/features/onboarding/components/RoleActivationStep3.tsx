import React from 'react';
import { Award, Layers, Users } from 'lucide-react';
import { RoleActivationPayload } from '../types/onboarding.types';

interface Step3Props {
  targetRole?: string;
  formData: RoleActivationPayload;
  onChange: (patch: Partial<RoleActivationPayload>) => void;
}

export const RoleActivationStep3: React.FC<Step3Props> = ({
  targetRole = 'RECRUITER',
  formData,
  onChange,
}) => {
  const roleData = formData.roleSpecificData || {};

  const handleSubChange = (key: string, val: unknown) => {
    onChange({
      roleSpecificData: {
        ...roleData,
        [key]: val,
      },
    });
  };

  return (
    <div className="space-y-4">
      <div className="border-b border-slate-100 pb-3">
        <h2 className="text-lg font-bold text-slate-900">3. Role Permissions &amp; Capabilities</h2>
        <p className="text-xs text-slate-500">
          Seat specialization for <span className="font-semibold text-blue-600">{targetRole}</span> workflows.
        </p>
      </div>

      {targetRole === 'RECRUITER' && (
        <div className="space-y-3">
          <label className="block text-xs font-semibold text-slate-700">Primary Hiring Specialties</label>
          <div className="grid grid-cols-2 gap-2 text-xs">
            {['Engineering & Tech', 'Product & Design', 'Sales & Growth', 'Executive & Leadership'].map((spec) => (
              <label key={spec} className="flex items-center gap-2 p-2.5 rounded-lg border border-slate-200 hover:bg-slate-50 cursor-pointer">
                <input
                  type="checkbox"
                  defaultChecked
                  onChange={(e) => handleSubChange(`spec_${spec}`, e.target.checked)}
                  className="rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                />
                <span className="font-medium text-slate-700">{spec}</span>
              </label>
            ))}
          </div>
        </div>
      )}

      {targetRole === 'HIRING_MANAGER' && (
        <div className="space-y-3">
          <label className="block text-xs font-semibold text-slate-700">Team Scope &amp; Direct Reports</label>
          <div className="relative">
            <Users className="absolute left-3 top-2.5 w-4 h-4 text-slate-400" />
            <input
              type="text"
              placeholder="e.g. Core Platform Engineering (12 ICs)"
              value={(roleData.teamsManaged as string) || ''}
              onChange={(e) => handleSubChange('teamsManaged', e.target.value)}
              className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent"
            />
          </div>
        </div>
      )}

      {targetRole === 'INTERVIEWER' && (
        <div className="space-y-3">
          <label className="block text-xs font-semibold text-slate-700">Assessment Types Qualified</label>
          <div className="grid grid-cols-2 gap-2 text-xs">
            {['System Design', 'Coding & DSA', 'Behavioral / Values', 'Domain Deep-Dive'].map((type) => (
              <label key={type} className="flex items-center gap-2 p-2.5 rounded-lg border border-slate-200 hover:bg-slate-50 cursor-pointer">
                <input
                  type="checkbox"
                  defaultChecked
                  onChange={(e) => handleSubChange(`int_${type}`, e.target.checked)}
                  className="rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                />
                <span className="font-medium text-slate-700">{type}</span>
              </label>
            ))}
          </div>
        </div>
      )}

      {targetRole !== 'RECRUITER' && targetRole !== 'HIRING_MANAGER' && targetRole !== 'INTERVIEWER' && (
        <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 text-xs text-slate-600 space-y-1">
          <div className="flex items-center gap-1.5 font-semibold text-slate-800">
            <Award className="w-4 h-4 text-blue-600" />
            <span>Administrative Scope</span>
          </div>
          <p>This invitation grants enterprise management permissions across tenant workspaces.</p>
        </div>
      )}
    </div>
  );
};
