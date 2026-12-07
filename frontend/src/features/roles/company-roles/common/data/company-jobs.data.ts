export const JOB_STATUS_FILTERS = [
  { value: '', label: 'All Statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'DRAFT', label: 'Draft' },
  { value: 'PENDING_APPROVAL', label: 'Pending Approval' },
  { value: 'PAUSED', label: 'Paused' },
  { value: 'CLOSED', label: 'Closed' },
  { value: 'ARCHIVED', label: 'Archived' },
] as const;

export const JOB_SORT_OPTIONS = [
  { value: 'recent', label: 'Most Recent' },
  { value: 'title_asc', label: 'Title (A–Z)' },
  { value: 'applications_desc', label: 'Most Applicants' },
  { value: 'status', label: 'Status' },
] as const;
