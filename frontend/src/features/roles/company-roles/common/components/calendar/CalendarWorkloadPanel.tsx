import React from 'react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStatGrid } from '../metrics/CompanyStatGrid';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import { KpiMetricItem } from '../../types/company-common.types';
import { InterviewerWorkloadItem, TeamWorkloadSummary } from '../../types/company-calendar.types';

export const CalendarWorkloadPanel: React.FC<{ workload: TeamWorkloadSummary | null }> = ({ workload }) => {
  const kpis: KpiMetricItem[] = workload
    ? [
        { label: 'Team Interviews', value: workload.totalTeamInterviews, tone: 'blue' },
        { label: 'Scheduled Slots', value: workload.totalInterviewsScheduled, tone: 'green' },
        { label: 'Total Interview Hours', value: Math.round((workload.totalInterviewMinutes || 0) / 60), tone: 'default' },
        { label: 'Scheduling Conflicts', value: workload.conflictCount, tone: workload.conflictCount > 0 ? 'red' : 'default' },
      ]
    : [];

  return (
    <div className="space-y-5">
      <CompanyStatGrid items={kpis} />
      <CompanyDataTable<InterviewerWorkloadItem>
        rows={workload?.interviewers || []}
        getRowKey={(r, i) => String(r.userId ?? r.interviewerId ?? i)}
        emptyTitle="No interviewer workload recorded"
        emptyMessage="Scheduled interviews and interviewer capacity for this period will appear here."
        columns={[
          { key: 'name', header: 'Interviewer', render: (r) => <span className="font-medium">{r.name || r.email || `User #${r.userId}`}</span> },
          { key: 'count', header: 'Scheduled Interviews', render: (r) => r.scheduledCount ?? 0 },
          { key: 'mins', header: 'Total Minutes', render: (r) => `${r.totalMinutes ?? 0} min` },
          { key: 'conf', header: 'Conflicts', render: (r) => <span className={companyRoleStyles.badge}>{r.conflictCount ?? 0}</span> },
        ]}
      />
    </div>
  );
};
