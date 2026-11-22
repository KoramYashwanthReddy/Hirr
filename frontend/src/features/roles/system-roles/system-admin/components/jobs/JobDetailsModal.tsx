import React, { useEffect, useState } from 'react';
import {
  X, Briefcase, Building2, MapPin, DollarSign, Users, Eye,
  ExternalLink, Tag
} from 'lucide-react';
import { SystemAdminJobItem } from '../../types/system-admin.types';

export interface JobDetailsModalProps {
  job: SystemAdminJobItem | null;
  onClose: () => void;
  onUpdateStatus?: (id: number, status: string, reason?: string) => Promise<boolean>;
}

export const JobDetailsModal: React.FC<JobDetailsModalProps> = ({
  job,
  onClose,
  onUpdateStatus,
}) => {
  const [isUpdating, setIsUpdating] = useState<boolean>(false);
  const [selectedStatus, setSelectedStatus] = useState<string>(job?.status || 'ACTIVE');

  useEffect(() => {
    if (job) setSelectedStatus(job.status);
  }, [job]);

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    if (job) {
      window.addEventListener('keydown', handleKeyDown);
      document.body.style.overflow = 'hidden';
    }
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
      document.body.style.overflow = '';
    };
  }, [job, onClose]);

  if (!job) return null;

  const handleStatusChange = async (newStatus: string) => {
    if (!onUpdateStatus || newStatus === job.status) return;
    setIsUpdating(true);
    try {
      const ok = await onUpdateStatus(job.id, newStatus, `Moderated to ${newStatus}`);
      if (ok) setSelectedStatus(newStatus);
    } finally {
      setIsUpdating(false);
    }
  };

  const skillsList = job.skills
    ? job.skills.split(',').map((s) => s.trim()).filter(Boolean)
    : [];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-6 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
      <div className="bg-white rounded-3xl border border-slate-200 shadow-2xl max-w-3xl w-full max-h-[92vh] flex flex-col overflow-hidden animate-in zoom-in-95 duration-200">
        {/* Header */}
        <div className="p-5 sm:p-6 border-b border-slate-100 flex items-start justify-between gap-4 bg-slate-50/50">
          <div className="flex items-start gap-3.5">
            <div className="w-12 h-12 rounded-2xl bg-blue-600 text-white flex items-center justify-center font-display font-bold shadow-md shadow-blue-500/20 shrink-0">
              <Briefcase className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2 flex-wrap">
                <h2 className="font-display font-bold text-lg text-slate-900">{job.title}</h2>
                <span className={`px-2.5 py-0.5 rounded-full text-xs font-semibold ${
                  job.status === 'ACTIVE'
                    ? 'bg-emerald-50 text-emerald-700 border border-emerald-200'
                    : job.status === 'PAUSED'
                    ? 'bg-amber-50 text-amber-700 border border-amber-200'
                    : 'bg-slate-100 text-slate-700 border border-slate-200'
                }`}>
                  {job.status}
                </span>
              </div>
              <div className="flex items-center gap-3 text-xs text-slate-500 mt-1 flex-wrap">
                <span className="font-medium text-slate-700 flex items-center gap-1">
                  <Building2 className="w-3.5 h-3.5 text-blue-500" />
                  {job.company || 'Hyrr Workspace'}
                </span>
                <span>•</span>
                <span className="flex items-center gap-1">
                  <MapPin className="w-3.5 h-3.5 text-slate-400" />
                  {job.location || 'Remote'}
                </span>
                <span>•</span>
                <span className="font-mono text-slate-400">REQ-#{job.id}</span>
              </div>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-200/60 transition-colors cursor-pointer"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Modal Body */}
        <div className="flex-1 overflow-y-auto p-5 sm:p-6 space-y-6">
          {/* Key Metrics Grid */}
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            <div className="p-3.5 bg-slate-50/80 rounded-2xl border border-slate-100">
              <div className="flex items-center gap-2 text-slate-400 text-xs font-medium">
                <Users className="w-4 h-4 text-blue-500" />
                <span>Applicants</span>
              </div>
              <p className="font-display font-bold text-lg text-slate-900 mt-1">{job.applicationsCount ?? 0}</p>
            </div>
            <div className="p-3.5 bg-slate-50/80 rounded-2xl border border-slate-100">
              <div className="flex items-center gap-2 text-slate-400 text-xs font-medium">
                <Briefcase className="w-4 h-4 text-emerald-500" />
                <span>Openings</span>
              </div>
              <p className="font-display font-bold text-lg text-slate-900 mt-1">{job.openingsCount ?? 1}</p>
            </div>
            <div className="p-3.5 bg-slate-50/80 rounded-2xl border border-slate-100">
              <div className="flex items-center gap-2 text-slate-400 text-xs font-medium">
                <Eye className="w-4 h-4 text-violet-500" />
                <span>Views</span>
              </div>
              <p className="font-display font-bold text-lg text-slate-900 mt-1">{job.viewsCount ?? 0}</p>
            </div>
            <div className="p-3.5 bg-slate-50/80 rounded-2xl border border-slate-100">
              <div className="flex items-center gap-2 text-slate-400 text-xs font-medium">
                <DollarSign className="w-4 h-4 text-amber-500" />
                <span>Salary</span>
              </div>
              <p className="font-display font-bold text-sm text-slate-900 mt-1 truncate" title={job.salaryRange || 'Competitive'}>
                {job.salaryRange || 'Competitive'}
              </p>
            </div>
          </div>

          {/* Requisition Meta Details */}
          <div className="bg-white rounded-2xl border border-slate-100 p-4">
            <h4 className="text-xs font-semibold text-slate-400 uppercase tracking-wider mb-3">Requisition Specifications</h4>
            <div className="grid grid-cols-2 gap-3 text-xs">
              <div><span className="text-slate-400">Department:</span> <span className="font-medium text-slate-800">{job.department || 'General'}</span></div>
              <div><span className="text-slate-400">Type:</span> <span className="font-medium text-slate-800">{job.employmentType || 'Full-time'}</span></div>
              <div><span className="text-slate-400">Experience:</span> <span className="font-medium text-slate-800">{job.experienceLevel || 'Mid-Senior'}</span></div>
              <div><span className="text-slate-400">Posted By:</span> <span className="font-medium text-slate-800">{job.postedBy || 'Recruiter'}</span></div>
            </div>
          </div>

          {/* Required Skills */}
          {skillsList.length > 0 && (
            <div className="space-y-2">
              <h4 className="text-xs font-semibold text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
                <Tag className="w-3.5 h-3.5 text-blue-500" /> Target Competencies & Skills
              </h4>
              <div className="flex flex-wrap gap-1.5">
                {skillsList.map((skill, idx) => (
                  <span key={idx} className="px-2.5 py-1 rounded-lg text-xs font-medium bg-blue-50 text-blue-700 border border-blue-200/60">
                    {skill}
                  </span>
                ))}
              </div>
            </div>
          )}

          {/* Description */}
          {job.description && (
            <div className="space-y-2">
              <h4 className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Role Description</h4>
              <div className="p-4 bg-slate-50/60 rounded-2xl border border-slate-100 text-xs text-slate-700 leading-relaxed whitespace-pre-line">
                {job.description}
              </div>
            </div>
          )}

          {/* Status Moderation Controls */}
          {onUpdateStatus && (
            <div className="p-4 rounded-2xl border border-blue-100 bg-blue-50/30 flex items-center justify-between">
              <div>
                <h4 className="text-xs font-bold text-slate-900">Listing Moderation</h4>
                <p className="text-[11px] text-slate-500">Update live platform listing status</p>
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={isUpdating || selectedStatus === 'ACTIVE'}
                  onClick={() => handleStatusChange('ACTIVE')}
                  className="px-3 py-1.5 rounded-xl text-xs font-semibold bg-emerald-600 text-white hover:bg-emerald-700 disabled:opacity-40 transition-colors cursor-pointer"
                >
                  Set Active
                </button>
                <button
                  type="button"
                  disabled={isUpdating || selectedStatus === 'PAUSED'}
                  onClick={() => handleStatusChange('PAUSED')}
                  className="px-3 py-1.5 rounded-xl text-xs font-semibold bg-amber-600 text-white hover:bg-amber-700 disabled:opacity-40 transition-colors cursor-pointer"
                >
                  Pause
                </button>
                <button
                  type="button"
                  disabled={isUpdating || selectedStatus === 'CLOSED'}
                  onClick={() => handleStatusChange('CLOSED')}
                  className="px-3 py-1.5 rounded-xl text-xs font-semibold bg-slate-600 text-white hover:bg-slate-700 disabled:opacity-40 transition-colors cursor-pointer"
                >
                  Close
                </button>
              </div>
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="p-4 sm:p-5 border-t border-slate-100 bg-slate-50/50 flex items-center justify-between">
          <a
            href={`/system-admin/jobs/${job.id}`}
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-blue-600 hover:text-blue-700 transition-colors"
          >
            <ExternalLink className="w-3.5 h-3.5" />
            Open Dedicated Requisition Page
          </a>
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-xl text-xs font-medium text-slate-600 hover:bg-slate-200/60 transition-colors cursor-pointer"
          >
            Dismiss
          </button>
        </div>
      </div>
    </div>
  );
};
