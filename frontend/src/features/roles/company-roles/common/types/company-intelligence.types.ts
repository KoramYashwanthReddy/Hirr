export type IntelligencePeriod = '7d' | '30d' | '90d' | 'all';

export type IntelligenceTab = 'pipeline' | 'jobs' | 'workload' | 'interviews';

export interface RecruitmentOverviewMetrics {
  totalJobs: number;
  activeJobs: number;
  draftJobs: number;
  closedJobs: number;
  totalApplications: number;
  appliedCount: number;
  screeningCount: number;
  interviewCount: number;
  completedInterviewsCount: number;
  offerCount: number;
  hiredCount: number;
  rejectedCount: number;
  withdrawnCount: number;
  applicationToInterviewRate: number;
  interviewToOfferRate: number;
  offerAcceptanceRate: number;
  overallConversionRate: number;
  averageTimeToInterviewDays: number;
  averageTimeToHireDays: number;
  totalJobViews: number;
  totalJobSaves: number;
  applicationsGrowthRate?: number;
  hiresGrowthRate?: number;
  periodLabel?: string;
}

export interface FunnelStageItem {
  status: string;
  count: number;
  percentage: number;
}

export interface JobPerformanceItem {
  jobId: number;
  jobTitle: string;
  department?: string;
  location?: string;
  status: string;
  applicationsCount: number;
  screeningCount: number;
  interviewCount: number;
  offerCount: number;
  hiredCount: number;
  viewsCount: number;
  conversionRate: number;
  interviewRate: number;
}

export interface TrendPointItem {
  period: string;
  count: number;
}

export interface InterviewSummaryMetrics {
  totalInterviews: number;
  scheduledCount: number;
  completedCount: number;
  cancelledCount: number;
  rescheduledCount: number;
  noShowCount: number;
  completionRate: number;
  cancellationRate: number;
  noShowRate: number;
  averageDurationMinutes?: number;
}

export interface CompanyUsageMetrics {
  companyId: number;
  planCode?: string;
  planName?: string;
  activeJobsCount: number;
  activeJobsLimit: number;
  activeJobsRemaining: number;
  activeJobsPercentageConsumed: number;
  totalApplicationsMetered: number;
  totalInterviewsMetered: number;
  billingInterval?: string;
  isQuotaEnforced?: boolean;
}

export interface CompanyDashboardAnalytics {
  companyId: number;
  companyName?: string;
  overview: RecruitmentOverviewMetrics;
  funnelStages: FunnelStageItem[];
  topPerformingJobs: JobPerformanceItem[];
  dailyApplicationsTrend: TrendPointItem[];
  interviewSummary: InterviewSummaryMetrics;
  usageSummary?: CompanyUsageMetrics;
}

export interface RecruiterWorkloadMember {
  recruiterId: number;
  recruiterName: string;
  recruiterEmail: string;
  assignedJobsCount: number;
  activeJobsCount: number;
  assignedApplicationsCount: number;
  pendingReviewCount: number;
  interviewCount: number;
  offerCount: number;
  hiredCount: number;
  scheduledInterviewsCount: number;
  averageTimeToStageDays: number;
  conversionRate: number;
}

export interface RecruiterWorkloadOverview {
  companyId: number;
  period: string;
  recruiters: RecruiterWorkloadMember[];
  totalAssignedJobs: number;
  totalAssignedApplications: number;
  totalPendingReviews: number;
  totalScheduledInterviews: number;
}
