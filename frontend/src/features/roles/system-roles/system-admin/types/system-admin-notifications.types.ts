export type NotificationSeverity = 'CRITICAL' | 'WARNING' | 'INFO' | 'SUCCESS';

export type NotificationChannel = 'EMAIL' | 'SMS' | 'IN_APP' | 'WEBHOOK' | 'PUSH';

export type NotificationTargetAudience = 'ALL' | 'TENANT_ADMINS' | 'RECRUITERS' | 'CANDIDATES' | 'OPERATORS';

export type NotificationDeliveryStatus = 'DELIVERED' | 'FAILED' | 'PENDING' | 'RETRYING';

export type NotificationTabId =
  | 'feed'
  | 'alerts'
  | 'deliveries'
  | 'broadcast'
  | 'templates'
  | 'channels'
  | 'analytics';

export interface SystemNotificationItem {
  id: string;
  title: string;
  message: string;
  severity: NotificationSeverity;
  channel: NotificationChannel;
  category: string;
  timestamp: string;
  read: boolean;
  recipientEmail?: string;
  correlationId?: string;
  actionUrl?: string;
}

export interface NotificationDeliveryItem {
  id: string;
  recipient: string;
  channel: NotificationChannel;
  subject: string;
  status: NotificationDeliveryStatus;
  dispatchedAt: string;
  latencyMs: number;
  retryCount: number;
  errorReason?: string;
}

export interface NotificationTemplateItem {
  id: string;
  name: string;
  channel: NotificationChannel;
  subject: string;
  category: string;
  active: boolean;
  updatedAt: string;
  variables: string[];
  body?: string;
  templateKey?: string;
}

export interface UpdateTemplatePayload {
  name: string;
  category: string;
  channel: NotificationChannel;
  subject: string;
  body: string;
  active?: boolean;
  variables: string[];
}

export interface CreateTemplatePayload {
  name: string;
  templateKey?: string;
  category: string;
  channel: NotificationChannel;
  subject: string;
  body: string;
  variables: string[];
}

export interface NotificationBroadcastPayload {
  title: string;
  message: string;
  severity: NotificationSeverity;
  targetAudience: NotificationTargetAudience;
  channels: NotificationChannel[];
}

export interface NotificationAnalyticsMetrics {
  totalDispatched24h: number;
  deliverySuccessRate: number;
  avgDeliveryLatencyMs: number;
  activeUnreadAlerts: number;
  criticalIncidentsCount: number;
  bouncedDeliveriesCount: number;
  channelDistribution: {
    email: number;
    inApp: number;
    sms: number;
    webhook: number;
  };
}
