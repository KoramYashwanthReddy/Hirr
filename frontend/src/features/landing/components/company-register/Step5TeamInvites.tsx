import React from 'react';
import { ArrowRight, Plus, X, Users } from 'lucide-react';
import { authStyles } from '../../../auth/styles/auth.styles';
import type { TeamInviteItem } from '../../types/company-register.types';

interface Step5Props {
  teamInvites: TeamInviteItem[];
  inviteEmail: string;
  setInviteEmail: (val: string) => void;
  inviteRole: TeamInviteItem['role'];
  setInviteRole: (val: TeamInviteItem['role']) => void;
  onAddInvite: () => void;
  onRemoveInvite: (email: string) => void;
  onNext: () => void;
  onBack: () => void;
}

export const Step5TeamInvites: React.FC<Step5Props> = ({
  teamInvites, inviteEmail, setInviteEmail, inviteRole,
  setInviteRole, onAddInvite, onRemoveInvite, onNext, onBack,
}) => {
  const handleAddSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onAddInvite();
  };

  return (
    <div className={authStyles.form}>
      <div className="text-center mb-6">
        <h2 className={authStyles.title}>Hiring team seats</h2>
        <p className={authStyles.subtitle}>
          Invite recruiters, hiring managers, and interviewers to collaborate.
        </p>
      </div>

      {/* Add Colleague Row */}
      <form onSubmit={handleAddSubmit} className="flex gap-2">
        <div className="flex-1">
          <input
            type="email"
            placeholder="colleague@yourcompany.com"
            value={inviteEmail}
            onChange={(e) => setInviteEmail(e.target.value)}
            className={authStyles.input}
          />
        </div>

        <select
          value={inviteRole}
          onChange={(e) => setInviteRole(e.target.value as TeamInviteItem['role'])}
          className="px-3 py-2 text-xs bg-white border border-slate-200 rounded-xl text-slate-900 focus:outline-none focus:border-blue-600"
        >
          <option value="RECRUITER">Recruiter</option>
          <option value="HIRING_MANAGER">Hiring Manager</option>
          <option value="INTERVIEWER">Interviewer</option>
          <option value="ADMIN">Admin</option>
        </select>

        <button
          type="submit"
          disabled={!inviteEmail || !inviteEmail.includes('@')}
          className="flex items-center justify-center gap-1 rounded-xl bg-slate-900 px-3.5 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-40 transition-colors shrink-0"
        >
          <Plus size={14} />
          <span>Add</span>
        </button>
      </form>

      {/* Invites Box */}
      <div className="min-h-[110px] rounded-xl border border-dashed border-slate-200 bg-slate-50/60 p-3.5">
        {teamInvites.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-5 text-center text-xs text-slate-400">
            <Users size={22} className="mb-1.5 stroke-1 text-slate-400" />
            <p>No colleagues queued yet. You can also invite team members later from the admin console.</p>
          </div>
        ) : (
          <ul className="m-0 flex list-none flex-col gap-2 p-0">
            {teamInvites.map((member) => (
              <li
                key={member.email}
                className="flex items-center justify-between rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs"
              >
                <div className="flex items-center gap-2">
                  <span className="font-semibold text-slate-800">{member.email}</span>
                  <span className="rounded bg-slate-100 px-1.5 py-0.5 font-mono text-[10px] font-bold text-blue-600">
                    {member.role}
                  </span>
                </div>
                <button
                  type="button"
                  onClick={() => onRemoveInvite(member.email)}
                  className="text-slate-400 hover:text-red-600 transition-colors"
                  aria-label={`Remove ${member.email}`}
                >
                  <X size={14} />
                </button>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div className="pt-2 flex flex-col gap-2.5">
        <button
          type="button"
          onClick={onNext}
          className={authStyles.submitButton}
        >
          <span>Continue to Review</span>
          <ArrowRight size={16} />
        </button>

        <button
          type="button"
          onClick={onBack}
          className="text-center text-xs font-medium text-slate-500 hover:text-slate-800 transition-colors"
        >
          &larr; Back to Verification
        </button>
      </div>
    </div>
  );
};
