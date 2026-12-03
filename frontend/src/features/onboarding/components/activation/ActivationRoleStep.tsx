import React from 'react';
import { Check, Shield, ShieldCheck, Briefcase, Target, Video } from 'lucide-react';
import { DynamicPlan } from '../../api/post-verification.api';

export const ROLES_CATALOG = [
  {
    role: 'COMPANY_OWNER',
    displayName: 'Company Owner',
    icon: Shield,
    badge: 'Executive',
    description: 'Full statutory, financial, legal, and operational oversight of the company workspace.',
    permissions: ['Manage Billing & Plans', 'Statutory Compliance', 'Invite Team Members', 'All Pipelines Access'],
  },
  {
    role: 'COMPANY_ADMIN',
    displayName: 'Company Administrator',
    icon: ShieldCheck,
    badge: 'Governance',
    description: 'Configure platform integrations, manage team roles, and oversee company-wide policies.',
    permissions: ['Team Role Management', 'ATS Integration Config', 'Compliance Audits', 'Reports & Analytics'],
  },
  {
    role: 'RECRUITER',
    displayName: 'Senior Recruiter',
    icon: Briefcase,
    badge: 'Talent Acquisition',
    description: 'Create job requisitions, source candidates, review applications, and manage hiring pipelines.',
    permissions: ['Job Publishing', 'Resume Intelligence', 'Candidate Outreach', 'Pipeline Management'],
  },
  {
    role: 'HIRING_MANAGER',
    displayName: 'Hiring Manager',
    icon: Target,
    badge: 'Department Lead',
    description: 'Review shortlists, conduct evaluations, score candidates, and approve job requisitions.',
    permissions: ['Requisition Approvals', 'Candidate Shortlisting', 'Offer Authorizations', 'Team Feedback'],
  },
  {
    role: 'INTERVIEWER',
    displayName: 'Technical Interviewer',
    icon: Video,
    badge: 'Evaluation',
    description: 'Conduct structured interviews, evaluate technical competencies, and submit scoring assessments.',
    permissions: ['Interview Calendar', 'Scorecard Submission', 'Assessment Notes', 'Candidate Evaluation'],
  },
];

interface ActivationRoleStepProps {
  selectedPlan: DynamicPlan | null;
  selectedRole: string;
  onSelectRole: (role: string) => void;
  firstName: string;
  onFirstNameChange: (val: string) => void;
  lastName: string;
  onLastNameChange: (val: string) => void;
  jobTitle: string;
  onJobTitleChange: (val: string) => void;
  department: string;
  onDepartmentChange: (val: string) => void;
}

export const ActivationRoleStep: React.FC<ActivationRoleStepProps> = ({
  selectedPlan,
  selectedRole,
  onSelectRole,
  firstName,
  onFirstNameChange,
  lastName,
  onLastNameChange,
  jobTitle,
  onJobTitleChange,
  department,
  onDepartmentChange,
}) => {
  return (
    <div className="space-y-6 animate-in fade-in slide-in-from-bottom-2 duration-200">
      <div className="bg-white p-4 sm:p-5 rounded-2xl border border-zinc-200 shadow-2xs space-y-1">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-bold text-zinc-950 font-display">Assign Platform Role &amp; Seats</h3>
          <span className="text-[11px] font-mono font-bold text-blue-700 bg-blue-50 px-2 py-0.5 rounded-md border border-blue-200">
            Plan: {selectedPlan?.name || 'Selected Tier'}
          </span>
        </div>
        <p className="text-xs text-zinc-500">
          Select your primary operational role in this company workspace. Seats are provisioned according to your {selectedPlan?.name} entitlement.
        </p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
        {ROLES_CATALOG.map((rc) => {
          const Icon = rc.icon;
          const isSelected = selectedRole === rc.role;

          return (
            <div
              key={rc.role}
              onClick={() => onSelectRole(rc.role)}
              className={`p-4 rounded-2xl border-2 transition-all cursor-pointer flex flex-col justify-between space-y-3 ${
                isSelected
                  ? 'bg-blue-50/60 border-blue-600 shadow-xs ring-1 ring-blue-600/20'
                  : 'bg-white border-zinc-200 hover:border-zinc-300'
              }`}
            >
              <div className="space-y-2">
                <div className="flex items-center justify-between">
                  <div className={`w-8 h-8 rounded-xl flex items-center justify-center border ${
                    isSelected ? 'bg-blue-600 text-white border-blue-600' : 'bg-zinc-100 text-zinc-700 border-zinc-200'
                  }`}>
                    <Icon size={16} />
                  </div>
                  <span className="text-[10px] font-mono font-bold text-zinc-500 px-2 py-0.5 rounded bg-zinc-100">
                    {rc.badge}
                  </span>
                </div>

                <div>
                  <h4 className="text-xs font-bold text-zinc-950 font-display">{rc.displayName}</h4>
                  <p className="text-[11px] text-zinc-500 leading-snug mt-1">{rc.description}</p>
                </div>

                <div className="space-y-1 pt-2 border-t border-zinc-100">
                  {rc.permissions.slice(0, 2).map((perm, idx) => (
                    <div key={idx} className="flex items-center gap-1.5 text-[10px] text-zinc-600 font-medium">
                      <Check size={11} className="text-emerald-600 shrink-0" />
                      <span className="truncate">{perm}</span>
                    </div>
                  ))}
                </div>
              </div>

              <div className="pt-2 border-t border-zinc-100 flex items-center justify-between">
                <span className="text-[10px] font-mono text-zinc-400">Workspace: {rc.displayName}</span>
                <div className={`w-4 h-4 rounded-full border flex items-center justify-center ${
                  isSelected ? 'border-blue-600 bg-blue-600 text-white' : 'border-zinc-300'
                }`}>
                  {isSelected && <Check size={10} strokeWidth={3} />}
                </div>
              </div>
            </div>
          );
        })}
      </div>

      <div className="bg-white p-5 rounded-2xl border border-zinc-200 space-y-4 shadow-2xs">
        <div className="border-b border-zinc-100 pb-2">
          <h4 className="text-xs font-bold text-zinc-900 font-display uppercase tracking-wider">
            Profile &amp; Department Attestation
          </h4>
          <p className="text-[11px] text-zinc-500">Your profile information attached to this company seat.</p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
          <div>
            <label className="block font-semibold text-zinc-700 mb-1">First Name *</label>
            <input
              type="text"
              required
              value={firstName}
              onChange={(e) => onFirstNameChange(e.target.value)}
              placeholder="e.g. Suguna"
              className="w-full px-3 py-2 text-xs rounded-xl border border-zinc-300 focus:outline-none focus:ring-2 focus:ring-blue-600"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Last Name *</label>
            <input
              type="text"
              required
              value={lastName}
              onChange={(e) => onLastNameChange(e.target.value)}
              placeholder="e.g. Koram"
              className="w-full px-3 py-2 text-xs rounded-xl border border-zinc-300 focus:outline-none focus:ring-2 focus:ring-blue-600"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Business Job Title</label>
            <input
              type="text"
              value={jobTitle}
              onChange={(e) => onJobTitleChange(e.target.value)}
              placeholder="e.g. Head of Talent Acquisition"
              className="w-full px-3 py-2 text-xs rounded-xl border border-zinc-300 focus:outline-none focus:ring-2 focus:ring-blue-600"
            />
          </div>

          <div>
            <label className="block font-semibold text-zinc-700 mb-1">Department</label>
            <input
              type="text"
              value={department}
              onChange={(e) => onDepartmentChange(e.target.value)}
              placeholder="e.g. Human Resources / Engineering"
              className="w-full px-3 py-2 text-xs rounded-xl border border-zinc-300 focus:outline-none focus:ring-2 focus:ring-blue-600"
            />
          </div>
        </div>
      </div>
    </div>
  );
};
