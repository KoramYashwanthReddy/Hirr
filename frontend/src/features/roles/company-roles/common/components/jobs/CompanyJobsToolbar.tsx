import React from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { JOB_SORT_OPTIONS, JOB_STATUS_FILTERS } from '../../data/company-jobs.data';

export interface CompanyJobsToolbarProps {
  search: string;
  status: string;
  department: string;
  location: string;
  sort: string;
  departments: string[];
  onSearchChange: (value: string) => void;
  onStatusChange: (value: string) => void;
  onDepartmentChange: (value: string) => void;
  onLocationChange: (value: string) => void;
  onSortChange: (value: string) => void;
  onRefresh: () => void;
  onCreateClick: () => void;
}

export const CompanyJobsToolbar: React.FC<CompanyJobsToolbarProps> = ({
  search,
  status,
  department,
  location,
  sort,
  departments,
  onSearchChange,
  onStatusChange,
  onDepartmentChange,
  onLocationChange,
  onSortChange,
  onRefresh,
  onCreateClick,
}) => (
  <div className="flex flex-col xl:flex-row xl:items-center xl:justify-between gap-3">
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-2.5 flex-1">
      <input
        type="search"
        value={search}
        onChange={(e) => onSearchChange(e.target.value)}
        placeholder="Search title or req code..."
        aria-label="Search job postings"
        className={companyRoleStyles.input}
      />
      <input
        type="search"
        value={location}
        onChange={(e) => onLocationChange(e.target.value)}
        placeholder="Filter location..."
        aria-label="Filter by location"
        className={companyRoleStyles.input}
      />
      <select value={status} onChange={(e) => onStatusChange(e.target.value)} aria-label="Filter by status" className={companyRoleStyles.input}>
        {JOB_STATUS_FILTERS.map((opt) => (
          <option key={opt.value || 'ALL'} value={opt.value}>{opt.label}</option>
        ))}
      </select>
      <select value={department} onChange={(e) => onDepartmentChange(e.target.value)} aria-label="Filter by department" className={companyRoleStyles.input}>
        <option value="">All Departments</option>
        {departments.map((dept) => <option key={dept} value={dept}>{dept}</option>)}
      </select>
      <select value={sort} onChange={(e) => onSortChange(e.target.value)} aria-label="Sort jobs" className={companyRoleStyles.input}>
        {JOB_SORT_OPTIONS.map((opt) => <option key={opt.value} value={opt.value}>{opt.label}</option>)}
      </select>
    </div>
    <div className="flex items-center gap-2">
      <button type="button" onClick={onRefresh} className={companyRoleStyles.secondaryBtn}>Refresh</button>
      <button type="button" onClick={onCreateClick} className={companyRoleStyles.primaryBtn}>+ Post New Job</button>
    </div>
  </div>
);
