export interface SupportMetrics {
  totalTickets: number;
  openTickets: number;
  inProgressTickets: number;
  awaitingCustomerAction: number;
  resolvedTickets: number;
  closedTickets: number;
  lastRefreshedAt?: string;
}

export interface SupportTicketSummary {
  id: number;
  publicReference: string;
  subject: string;
  description?: string;
  categoryName?: string;
  subcategoryName?: string;
  priority?: string;
  severity?: string;
  status: string;
  waitingReason?: string;
  companyId?: string;
  hasResolution?: boolean;
  resolutionSummary?: string;
  resolutionType?: string;
  createdAt?: string;
  updatedAt?: string;
  resolvedAt?: string;
}

export interface SupportDashboardActivity {
  id?: number;
  eventType?: string;
  description?: string;
  actorName?: string;
  createdAt?: string;
}

export interface SupportDashboardData {
  userId: number;
  email: string;
  displayName: string;
  currentCompanyId?: string;
  availableCompanies?: string[];
  metrics: SupportMetrics;
  attentionRequiredTickets: SupportTicketSummary[];
  recentTickets: SupportTicketSummary[];
  recentActivities: SupportDashboardActivity[];
}

export interface SupportTicketPage {
  content: SupportTicketSummary[];
  totalElements: number;
  totalPages: number;
  page: number;
  size: number;
}

export interface SupportCategory {
  id: number;
  code: string;
  name: string;
  description?: string;
  isActive: boolean;
}

export interface SupportSubcategory {
  id: number;
  categoryId: number;
  code: string;
  name: string;
  description?: string;
}

export interface SupportCustomFieldOption {
  value: string;
  label: string;
}

export interface SupportCustomField {
  id: number;
  fieldKey: string;
  label: string;
  helpText?: string;
  fieldType: 'TEXT' | 'LONG_TEXT' | 'NUMBER' | 'BOOLEAN' | 'DATE' | 'SINGLE_SELECT' | string;
  isRequired: boolean;
  options?: SupportCustomFieldOption[];
  minLength?: number;
  maxLength?: number;
  minValue?: number;
  maxValue?: number;
  defaultValue?: string;
}

export interface GuidedTicketConfig {
  requesterUserId: number;
  requesterEmail: string;
  requesterName: string;
  availableCompanyContexts?: string[];
  categories: SupportCategory[];
  subcategoriesByCategory: Record<string, SupportSubcategory[]>;
  popularTags: { id: number; name: string }[];
  globalCustomFields: SupportCustomField[];
  supportedUrgencies: string[];
  supportedImpacts: string[];
}

export interface GuidedTicketPayload {
  subject: string;
  description: string;
  companyId?: string;
  categoryId?: number;
  subcategoryId?: number;
  tags?: string[];
  customFields?: Record<string, unknown>;
  customerReportedUrgency?: string;
  customerReportedImpact?: string;
  channel?: string;
  idempotencyKey?: string;
}

export interface SupportTicketTimeline {
  publicReference: string;
  ticketId: number;
  subject: string;
  status: string;
  priority?: string;
  categoryName?: string;
  companyId?: string;
  hasResolution?: boolean;
  resolutionSummary?: string;
  createdAt?: string;
  updatedAt?: string;
  events: SupportDashboardActivity[];
  conversationStatus?: string;
}

export interface SupportMessageItem {
  id: number;
  messageId?: string;
  senderName?: string;
  senderEmail?: string;
  senderRole?: string;
  senderType?: 'CUSTOMER' | 'AGENT' | 'SYSTEM' | string;
  content: string;
  createdAt?: string;
}

export interface SupportAttachmentItem {
  id: number;
  fileName: string;
  contentType?: string;
  fileSize?: number;
  uploadedByName?: string;
  createdAt?: string;
}

export interface SupportFeedbackEligibility {
  eligible: boolean;
  alreadySubmitted?: boolean;
  reason?: string;
}

export interface SupportFeedbackRecord {
  id?: number;
  rating: number;
  feedbackCategory?: string;
  comment?: string;
  createdAt?: string;
}

export interface SupportPreferences {
  userId?: number;
  emailNotificationsEnabled: boolean;
  inAppNotificationsEnabled: boolean;
  feedbackInvitationsEnabled: boolean;
  preferredChannel: string;
  mandatorySecurityAlertsEnabled: boolean;
}

export interface KnowledgeArticleSummary {
  id: number;
  slug?: string;
  title: string;
  summary?: string;
  categoryName?: string;
  publishedAt?: string;
}

export interface KnowledgeArticleDetail extends KnowledgeArticleSummary {
  content?: string;
  body?: string;
  tags?: string[];
}

export interface PublicServiceStatusOverview {
  overallSystemStatus: 'OPERATIONAL' | 'DEGRADED' | 'OUTAGE' | string;
  overallStatusMessage?: string;
  generatedAt?: string;
  services?: { name: string; status: string; description?: string }[];
  activeAdvisories?: { reference?: string; title?: string; severity?: string; message?: string }[];
}

export interface SupportTicketFilters {
  query: string;
  status: string;
  priority: string;
}
