import React, { useState } from 'react';
import {
  Briefcase, Building2, MapPin, Users, Eye, CheckCircle2,
  Clock, DollarSign,
} from 'lucide-react';
import { SystemAdminJobItem } from '../../types/system-admin.types';

export interface SystemAdminJobListItemProps {
  job: SystemAdminJobItem;
  onSelect: (job: SystemAdminJobItem) => void;
}

export const SystemAdminJobListItem: React.FC<SystemAdminJobListItemProps> = ({ job, onSelect }) => {
  const [isHovered, setIsHovered] = useState<boolean>(false);

  const isActive = job.status === 'ACTIVE' || job.status === 'PUBLISHED';
  const isPaused = job.status === 'PAUSED';

  return (
    <tr
      onMouseEnter={() => setIsHovered(true)}
      onMouseLeave={() => setIsHovered(false)}
      onClick={() => onSelect(job)}
      className={`group transition-colors duration-150 cursor-pointer border-b border-slate-100 ${
        isHovered ? 'bg-blue-50/40' : 'hover:bg-slate-50/70'
      }`}
    >
      {/* 1. Job Title & Department */}
      <td className="py-3.5 px-4 align-top">
        <div className="flex items-center gap-2">
          <span className="font-display font-bold text-xs text-slate-900 group-hover:text-blue-600 transition-colors">
            {job.title}
          </span>
        </div>
        <div className="flex items-center gap-3 text-[11px] text-slate-500 mt-1">
          {job.department && <span>{job.department}</span>}
          {job.location && (
            <span className="flex items-center gap-0.5 text-slate-400">
              <MapPin className="w-3 h-3 text-slate-400" />
              {job.location}
            </span>
          )}
        </div>

        {/* Dynamic hover telemetry sub-row */}
        {isHovered && job.skills && (
          <div className="flex items-center gap-1.5 mt-1.5 animate-in fade-in duration-150 flex-wrap">
            {job.skills.split(',').slice(0, 3).map((s, idx) => (
              <span key={idx} className="px-1.5 py-0.2 rounded text-[10px] bg-white border border-slate-200 text-slate-600 font-mono">
                {s.trim()}
              </span>
            ))}
          </div>
        )}
      </td>

      {/* 2. Company & Workspace */}
      <td className="py-3.5 px-4 align-top whitespace-nowrap text-xs">
        <div className="flex items-center gap-1.5 font-medium text-slate-800">
          <Building2 className="w-3.5 h-3.5 text-blue-600" />
          <span>{job.company}</span>
        </div>
        {job.companyDomain && (
          <span className="text-[11px] font-mono text-slate-400 mt-0.5 block">{job.companyDomain}</span>
        )}
      </td>

      {/* 3. Status Pill */}
      <td className="py-3.5 px-4 align-top whitespace-nowrap">
        <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider ${
          isActive
            ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
            : isPaused
            ? 'bg-amber-50 text-amber-700 border border-amber-200'
            : 'bg-slate-100 text-slate-600 border border-slate-200'
        }`}>
          {isActive ? <CheckCircle2 className="w-3 h-3 text-emerald-600" /> : <Clock className="w-3 h-3" />}
          {job.status}
        </span>
      </td>

      {/* 4. Compensation / Salary */}
      <td className="py-3.5 px-4 align-top whitespace-nowrap text-xs text-slate-700 font-medium">
        {job.salaryRange || 'Disclosed upon request'}
      </td>

      {/* 5. Metrics (Applicants / Openings) */}
      <td className="py-3.5 px-4 align-top whitespace-nowrap text-xs">
        <div className="flex items-center gap-3">
          <span className="inline-flex items-center gap-1 text-slate-700 font-bold">
            <Users className="w-3 h-3 text-blue-600" />
            {job.applicationsCount ?? 0}
          </span>
          <span className="text-[11px] text-slate-400">({job.openingsCount ?? 1} pos)</span>
        </div>
        {isHovered && (
          <div className="text-[10px] font-mono text-slate-400 mt-0.5 flex items-center gap-1">
            <Eye className="w-3 h-3" /> {job.viewsCount ?? 0} views
          </div>
        )}
      </td>

      {/* 6. Inspect Action */}
      <td className="py-3.5 px-4 align-top whitespace-nowrap text-right">
        <button
          type="button"
          onClick={(e) => {
            e.stopPropagation();
            onSelect(job);
          }}
          className="inline-flex items-center gap-1 px-2.5 py-1 rounded-xl text-xs font-bold text-slate-600 hover:text-blue-600 hover:bg-blue-50 transition-all cursor-pointer border border-transparent hover:border-blue-200"
        >
          <Eye className="w-3.5 h-3.5" />
          <span>Inspect</span>
        </button>
      </td>
    </tr>
  );
};
