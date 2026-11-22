import React from 'react';
import {
  Users,
  Briefcase,
  Eye,
  DollarSign,
  Tag,
  Building2,
  MapPin,
  Calendar,
  Clock,
  ShieldCheck,
} from 'lucide-react';
import { SystemAdminJobItem } from '../../types/system-admin.types';

export interface JobDetailOverviewTabProps {
  job: SystemAdminJobItem;
}

export const JobDetailOverviewTab: React.FC<JobDetailOverviewTabProps> = ({ job }) => {
  const skillsList = job.skills
    ? job.skills.split(',').map((s) => s.trim()).filter(Boolean)
    : [];

  return (
    <div className="space-y-5">
      {/* 1. Key Metrics Cards */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <div className="p-4 bg-white rounded-2xl border border-slate-200/90 shadow-2xs">
          <div className="flex items-center gap-2 text-slate-400 text-xs font-medium">
            <Users className="w-4 h-4 text-blue-500" />
            <span>Applicants</span>
          </div>
          <p className="font-display font-bold text-2xl text-slate-900 mt-1">
            {job.applicationsCount ?? 0}
          </p>
        </div>

        <div className="p-4 bg-white rounded-2xl border border-slate-200/90 shadow-2xs">
          <div className="flex items-center gap-2 text-slate-400 text-xs font-medium">
            <Briefcase className="w-4 h-4 text-emerald-500" />
            <span>Openings</span>
          </div>
          <p className="font-display font-bold text-2xl text-slate-900 mt-1">
            {job.openingsCount ?? 1}
          </p>
        </div>

        <div className="p-4 bg-white rounded-2xl border border-slate-200/90 shadow-2xs">
          <div className="flex items-center gap-2 text-slate-400 text-xs font-medium">
            <Eye className="w-4 h-4 text-violet-500" />
            <span>Candidate Views</span>
          </div>
          <p className="font-display font-bold text-2xl text-slate-900 mt-1">
            {job.viewsCount ?? 0}
          </p>
        </div>

        <div className="p-4 bg-white rounded-2xl border border-slate-200/90 shadow-2xs">
          <div className="flex items-center gap-2 text-slate-400 text-xs font-medium">
            <DollarSign className="w-4 h-4 text-amber-500" />
            <span>Compensation</span>
          </div>
          <p className="font-display font-bold text-base text-slate-900 mt-1 truncate" title={job.salaryRange || 'Competitive'}>
            {job.salaryRange || 'Competitive'}
          </p>
        </div>
      </div>

      {/* 2. Requisition Specifications */}
      <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-5">
        <h3 className="text-xs font-semibold text-slate-400 uppercase tracking-wider mb-4">
          Requisition Specifications &amp; Attributes
        </h3>
        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-4 gap-4 text-xs">
          <div>
            <span className="text-slate-400 block">Department:</span>
            <span className="font-semibold text-slate-800 text-sm">{job.department || 'General'}</span>
          </div>
          <div>
            <span className="text-slate-400 block">Employment Type:</span>
            <span className="font-semibold text-slate-800 text-sm">{job.employmentType || 'Full-time'}</span>
          </div>
          <div>
            <span className="text-slate-400 block">Experience Level:</span>
            <span className="font-semibold text-slate-800 text-sm">{job.experienceLevel || 'Not specified'}</span>
          </div>
          <div>
            <span className="text-slate-400 block">Posted By:</span>
            <span className="font-semibold text-slate-800 text-sm">{job.postedBy || 'Admin'}</span>
          </div>
          <div>
            <span className="text-slate-400 block">Work Location:</span>
            <span className="font-semibold text-slate-800">{job.location || 'Remote'}</span>
          </div>
          <div>
            <span className="text-slate-400 block">Company Workspace:</span>
            <span className="font-semibold text-slate-800">{job.company}</span>
          </div>
          <div>
            <span className="text-slate-400 block">Contact Email:</span>
            <span className="font-semibold text-slate-800">{job.contactEmail || job.notificationEmail || 'Not specified'}</span>
          </div>
          <div>
            <span className="text-slate-400 block">Requisition Ref:</span>
            <span className="font-mono font-bold text-slate-800">REQ-#{job.id}</span>
          </div>
        </div>
      </div>

      {/* 3. Target Competencies & Skills */}
      {skillsList.length > 0 && (
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-5 space-y-3">
          <h3 className="text-xs font-semibold text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
            <Tag className="w-3.5 h-3.5 text-blue-500" />
            Target Competencies &amp; Technical Skills
          </h3>
          <div className="flex flex-wrap gap-2">
            {skillsList.map((skill, idx) => (
              <span
                key={idx}
                className="px-3 py-1.5 rounded-xl text-xs font-medium bg-blue-50 text-blue-700 border border-blue-200"
              >
                {skill}
              </span>
            ))}
          </div>
        </div>
      )}

      {/* 4. Description & Scope */}
      {job.description && (
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-5 space-y-2">
          <h3 className="text-xs font-semibold text-slate-400 uppercase tracking-wider">
            Role Description &amp; Objectives
          </h3>
          <p className="text-xs text-slate-700 leading-relaxed whitespace-pre-line">
            {job.description}
          </p>
        </div>
      )}

      {/* 5. Key Responsibilities */}
      {job.responsibilities && (
        <div className="bg-white rounded-2xl border border-slate-200/90 shadow-2xs p-5 space-y-2">
          <h3 className="text-xs font-semibold text-slate-400 uppercase tracking-wider">
            Key Responsibilities &amp; Deliverables
          </h3>
          <p className="text-xs text-slate-700 leading-relaxed whitespace-pre-line">
            {job.responsibilities}
          </p>
        </div>
      )}
    </div>
  );
};
