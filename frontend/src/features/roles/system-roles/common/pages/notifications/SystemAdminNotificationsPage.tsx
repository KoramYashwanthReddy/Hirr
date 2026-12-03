import React from 'react';
import { useNavigate } from 'react-router-dom';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { useSystemAdminNotifications } from '../../../system-admin/hooks/useSystemAdminNotifications';
import {
  NotificationsHeader, NotificationsKpiCards, NotificationsFeedTab,
  NotificationsDeliveriesTab, NotificationsBroadcastTab, NotificationsTemplatesTab,
  NotificationsChannelsTab, NotificationsAnalyticsTab,
} from '../../../system-admin/components/notifications';
import { NotificationTabId } from '../../../system-admin/types/system-admin-notifications.types';

export interface SystemAdminNotificationsPageProps {
  activeRole?: string;
  initialTab?: NotificationTabId;
}

export const SystemAdminNotificationsPage: React.FC<SystemAdminNotificationsPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
  initialTab = 'feed',
}) => {
  const navigate = useNavigate();
  const {
    activeTab, notifications, deliveries, templates, metrics, unreadCount,
    isLoading, isDispatching, filterSeverity, setFilterSeverity, searchQuery,
    setSearchQuery, feedback, handleMarkRead, handleMarkAllRead, handleDismiss,
    handleBroadcast, handleCreateTemplate, handleUpdateTemplate, refreshData,
  } = useSystemAdminNotifications(initialTab);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Notification Center">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 animate-in fade-in duration-150">
        {feedback && (
          <div className={`mb-6 p-4 rounded-2xl border text-xs font-semibold flex items-center justify-between ${
            feedback.type === 'success' ? 'bg-emerald-50 text-emerald-800 border-emerald-200' : 'bg-rose-50 text-rose-800 border-rose-200'
          }`}>
            <span>{feedback.message}</span>
          </div>
        )}

        <NotificationsHeader
          unreadCount={unreadCount} isLoading={isLoading} onRefresh={refreshData}
          onMarkAllRead={handleMarkAllRead} onOpenBroadcast={() => navigate('/system-admin/notifications/broadcast')}
        />

        <NotificationsKpiCards metrics={metrics} unreadCount={unreadCount} />

        {activeTab === 'feed' && (
          <NotificationsFeedTab
            notifications={notifications} filterSeverity={filterSeverity}
            onFilterChange={setFilterSeverity} searchQuery={searchQuery}
            onSearchChange={setSearchQuery} onMarkRead={handleMarkRead} onDismiss={handleDismiss}
          />
        )}
        {activeTab === 'alerts' && (
          <NotificationsFeedTab
            notifications={notifications.filter((n) => n.severity === 'CRITICAL' || n.severity === 'WARNING')}
            filterSeverity={filterSeverity} onFilterChange={setFilterSeverity}
            searchQuery={searchQuery} onSearchChange={setSearchQuery}
            onMarkRead={handleMarkRead} onDismiss={handleDismiss}
          />
        )}
        {activeTab === 'deliveries' && <NotificationsDeliveriesTab deliveries={deliveries} />}
        {activeTab === 'broadcast' && <NotificationsBroadcastTab isDispatching={isDispatching} onBroadcast={handleBroadcast} />}
        {activeTab === 'templates' && (
          <NotificationsTemplatesTab
            templates={templates} onUpdateTemplate={handleUpdateTemplate} onCreateTemplate={handleCreateTemplate}
          />
        )}
        {activeTab === 'channels' && <NotificationsChannelsTab />}
        {activeTab === 'analytics' && <NotificationsAnalyticsTab metrics={metrics} />}
      </div>
    </AdminConsoleLayout>
  );
};

export default SystemAdminNotificationsPage;

export const SystemNotificationsPage = SystemAdminNotificationsPage;
