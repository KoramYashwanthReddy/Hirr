import React, { useState } from 'react';
import { X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import {
  DepartmentHeadCandidate,
  DepartmentItem,
  DepartmentPayload,
  DepartmentStatus,
  WorkMode,
} from '../../api/company-departments.api';

export interface DepartmentFormModalProps {
  initial?: DepartmentItem | null;
  candidates: DepartmentHeadCandidate[];
  onClose: () => void;
  onSubmit: (payload: DepartmentPayload, id?: number) => Promise<void>;
}

export const DepartmentFormModal: React.FC<DepartmentFormModalProps> = ({
  initial,
  candidates,
  onClose,
  onSubmit,
}) => {
  const [name, setName] = useState(initial?.name || '');
  const [code, setCode] = useState(initial?.code || '');
  const [division, setDivision] = useState(initial?.division || '');
  const [costCenter, setCostCenter] = useState(initial?.costCenter || '');
  const [departmentHeadId, setDepartmentHeadId] = useState(initial?.departmentHeadId ? String(initial.departmentHeadId) : '');
  const [hiringQuota, setHiringQuota] = useState(initial?.hiringQuota !== null && initial?.hiringQuota !== undefined ? String(initial.hiringQuota) : '');
  const [workMode, setWorkMode] = useState<WorkMode>(initial?.workMode || 'HYBRID');
  const [location, setLocation] = useState(initial?.location || '');
  const [status, setStatus] = useState<DepartmentStatus>(initial?.status || 'ACTIVE');
  const [description, setDescription] = useState(initial?.description || '');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      await onSubmit(
        {
          name: name.trim(),
          code: code.trim().toUpperCase(),
          division: division.trim() || undefined,
          costCenter: costCenter.trim() || undefined,
          departmentHeadId: departmentHeadId ? Number(departmentHeadId) : null,
          hiringQuota: hiringQuota !== '' ? Number(hiringQuota) : null,
          workMode,
          location: location.trim() || undefined,
          status,
          description: description.trim() || undefined,
        },
        initial?.id,
      );
      onClose();
    } catch (err) {
      setError((err as { message?: string })?.message || 'Failed to save department.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4" role="dialog" aria-modal="true" aria-labelledby="dept-modal-title">
      <div className="w-full max-w-lg rounded-2xl border border-[#E4E4E7] dark:border-[#27272A] bg-white dark:bg-[#121215] p-6 space-y-4 max-h-[90vh] overflow-y-auto">
        <div className="flex items-center justify-between">
          <h2 id="dept-modal-title" className={companyRoleStyles.sectionTitle}>
            {initial ? `Edit ${initial.name}` : 'Create Department'}
          </h2>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-1 rounded-lg text-[#71717A] hover:text-[#09090B] cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>
        {error && <div role="alert" className="rounded-lg bg-red-50 border border-red-200 p-3 text-xs text-red-700">{error}</div>}
        <form onSubmit={handleSubmit} className="space-y-3 text-xs">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="sm:col-span-2">
              <label htmlFor="dept-name" className="block font-medium mb-1">Department Name</label>
              <input id="dept-name" required maxLength={100} value={name} onChange={(e) => setName(e.target.value)} placeholder="Engineering" className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="dept-code" className="block font-medium mb-1">Code (2–6 chars)</label>
              <input id="dept-code" required minLength={2} maxLength={6} value={code} onChange={(e) => setCode(e.target.value.toUpperCase())} placeholder="ENG" className={`${companyRoleStyles.input} font-mono`} />
            </div>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label htmlFor="dept-head" className="block font-medium mb-1">Department Lead</label>
              <select id="dept-head" value={departmentHeadId} onChange={(e) => setDepartmentHeadId(e.target.value)} className={companyRoleStyles.input}>
                <option value="">Unassigned</option>
                {candidates.map((c) => <option key={c.userId} value={c.userId}>{c.name} ({c.role})</option>)}
              </select>
            </div>
            <div>
              <label htmlFor="dept-division" className="block font-medium mb-1">Division</label>
              <input id="dept-division" value={division} onChange={(e) => setDivision(e.target.value)} placeholder="Technology" className={companyRoleStyles.input} />
            </div>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label htmlFor="dept-cc" className="block font-medium mb-1">Cost Center</label>
              <input id="dept-cc" value={costCenter} onChange={(e) => setCostCenter(e.target.value)} placeholder="CC-104" className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="dept-quota" className="block font-medium mb-1">Hiring Quota</label>
              <input id="dept-quota" type="number" min={0} value={hiringQuota} onChange={(e) => setHiringQuota(e.target.value)} placeholder="10" className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="dept-mode" className="block font-medium mb-1">Work Mode</label>
              <select id="dept-mode" value={workMode} onChange={(e) => setWorkMode(e.target.value as WorkMode)} className={companyRoleStyles.input}>
                <option value="HYBRID">Hybrid</option>
                <option value="REMOTE">Remote</option>
                <option value="ONSITE">Onsite</option>
              </select>
            </div>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label htmlFor="dept-loc" className="block font-medium mb-1">Location</label>
              <input id="dept-loc" value={location} onChange={(e) => setLocation(e.target.value)} placeholder="Bengaluru / Remote" className={companyRoleStyles.input} />
            </div>
            <div>
              <label htmlFor="dept-status" className="block font-medium mb-1">Status</label>
              <select id="dept-status" value={status} onChange={(e) => setStatus(e.target.value as DepartmentStatus)} className={companyRoleStyles.input}>
                <option value="ACTIVE">Active</option>
                <option value="INACTIVE">Inactive</option>
                <option value="ARCHIVED">Archived</option>
              </select>
            </div>
          </div>
          <div>
            <label htmlFor="dept-desc" className="block font-medium mb-1">Description</label>
            <textarea id="dept-desc" rows={2} maxLength={500} value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Department mandate and hiring scope..." className={companyRoleStyles.input} />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}>Cancel</button>
            <button type="submit" disabled={submitting} className={companyRoleStyles.primaryBtn}>{submitting ? 'Saving...' : initial ? 'Save Changes' : 'Create Department'}</button>
          </div>
        </form>
      </div>
    </div>
  );
};
