import React from 'react';
import { Briefcase, Calendar } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { TeamMemberDetail } from '../../types/company-team.types';

export const TeamMemberWorkloadTab: React.FC<{ detail: TeamMemberDetail }> = ({ detail }) => (
  <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
    <div className={companyRoleStyles.card}>
      <div className="flex items-center gap-2 text-xs font-semibold mb-3">
        <Briefcase className="w-4 h-4 text-[#2563EB]" /> Assigned Jobs ({detail.assignedJobs?.length || 0})
      </div>
      {detail.assignedJobs?.length ? (
        <ul className="space-y-2 text-xs">
          {detail.assignedJobs.map((j) => (
            <li key={j.id} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A]">
              <div className="font-medium">{j.title}</div>
              <div className="text-[#71717A]">{j.department} • {j.status} • {j.applicantsCount ?? 0} applicants</div>
            </li>
          ))}
        </ul>
      ) : (
        <p className="text-xs text-[#71717A]">No jobs currently assigned.</p>
      )}
    </div>
    <div className={companyRoleStyles.card}>
      <div className="flex items-center gap-2 text-xs font-semibold mb-3">
        <Calendar className="w-4 h-4 text-[#2563EB]" /> Interviews ({detail.interviews?.length || 0})
      </div>
      {detail.interviews?.length ? (
        <ul className="space-y-2 text-xs">
          {detail.interviews.map((iv) => (
            <li key={iv.id} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A]">
              <div className="font-medium">{iv.candidateName || 'Candidate'} — {iv.jobTitle}</div>
              <div className="text-[#71717A]">{iv.scheduledAtFormatted} • {iv.status}</div>
            </li>
          ))}
        </ul>
      ) : (
        <p className="text-xs text-[#71717A]">No interviews recorded.</p>
      )}
    </div>
  </div>
);
