export interface CalendarSummary {
  id: number;
  name: string;
  description?: string;
  scope?: string;
  timezone?: string;
  isPrimary?: boolean;
  primary?: boolean;
  active?: boolean;
}

export interface CalendarEventItem {
  id: number;
  calendarId?: number;
  calendarName?: string;
  title: string;
  description?: string;
  eventType?: string;
  startTime: string;
  endTime: string;
  isAllDay?: boolean;
  timezone?: string;
  status?: string;
  candidateName?: string;
  candidateEmail?: string;
  jobTitle?: string;
  location?: string;
  meetingLink?: string;
  meetingMode?: string;
  color?: string;
}

export interface CreateCalendarEventPayload {
  title: string;
  description?: string;
  eventType: string;
  startTime: string;
  endTime: string;
  isAllDay?: boolean;
  timezone?: string;
  location?: string;
  meetingMode?: string;
  generateMeetingLink?: boolean;
}

export interface InterviewerWorkloadItem {
  userId?: number;
  interviewerId?: number;
  name?: string;
  email?: string;
  scheduledCount?: number;
  totalMinutes?: number;
  conflictCount?: number;
}

export interface TeamWorkloadSummary {
  companyId?: number;
  companyName?: string;
  totalTeamInterviews: number;
  totalInterviewsScheduled: number;
  totalInterviewMinutes: number;
  totalInterviewers: number;
  conflictCount: number;
  interviewers: InterviewerWorkloadItem[];
}

export interface WorkingHoursConfig {
  timezone?: string;
  mondayEnabled?: boolean;
  tuesdayEnabled?: boolean;
  wednesdayEnabled?: boolean;
  thursdayEnabled?: boolean;
  fridayEnabled?: boolean;
  saturdayEnabled?: boolean;
  sundayEnabled?: boolean;
  defaultStartTime?: string;
  defaultEndTime?: string;
}

export interface AvailabilityExceptionItem {
  id: number;
  title?: string;
  exceptionDate?: string;
  startTime?: string;
  endTime?: string;
  allDay?: boolean;
  reason?: string;
}

export interface CreateAvailabilityExceptionPayload {
  exceptionDate: string;
  title?: string;
  reason?: string;
  allDay?: boolean;
}

export interface CalendarConnectionItem {
  id: number;
  provider?: string;
  accountEmail?: string;
  calendarName?: string;
  status?: string;
  lastSyncedAt?: string;
}

export interface CalendarUserPreferences {
  defaultView?: string;
  weekStartDay?: string;
  timezone?: string;
  workingHoursStart?: string;
  workingHoursEnd?: string;
  showWeekends?: boolean;
  compactDensity?: boolean;
  highlightConflicts?: boolean;
  showDeclinedEvents?: boolean;
}

export interface SupportedTimezoneItem {
  zoneId?: string;
  id?: string;
  displayName?: string;
  label?: string;
}
