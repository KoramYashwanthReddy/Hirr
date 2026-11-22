import { systemAdminBillingOverviewApi } from './system-admin-billing-overview.api';
import { systemAdminSubscriptionsApi } from './system-admin-subscriptions.api';
import { systemAdminPlansApi } from './system-admin-plans.api';
import { systemAdminInvoicesApi } from './system-admin-invoices.api';
import { systemAdminTransactionsApi } from './system-admin-transactions.api';
import { systemAdminGatewaysApi } from './system-admin-gateways.api';
import { systemAdminDunningApi } from './system-admin-dunning.api';
import { systemAdminCouponsApi } from './system-admin-coupons.api';
import { systemAdminBillingSettingsApi } from './system-admin-billing-settings.api';
import { systemAdminQuotasApi } from './system-admin-quotas.api';
import { systemAdminBillingNotificationsApi } from './system-admin-billing-notifications.api';
import { systemAdminReconciliationApi } from './system-admin-reconciliation.api';
import { systemAdminPlanBuilderApi } from './system-admin-plan-builder.api';
import { systemAdminCatalogApi } from './system-admin-catalog.api';
import { systemAdminOverridesApi } from './system-admin-overrides.api';
import { systemAdminCacheApi } from './system-admin-cache.api';
import { systemAdminDiagnosticsApi } from './system-admin-diagnostics.api';
import { systemAdminMessagingApi } from './system-admin-messaging.api';
import { systemAdminFeaturesApi } from './system-admin-features.api';

export const systemAdminBillingApi = {
  ...systemAdminBillingOverviewApi,
  ...systemAdminSubscriptionsApi,
  ...systemAdminPlansApi,
  ...systemAdminPlanBuilderApi,
  ...systemAdminCatalogApi,
  ...systemAdminOverridesApi,
  ...systemAdminInvoicesApi,
  ...systemAdminTransactionsApi,
  ...systemAdminGatewaysApi,
  ...systemAdminDunningApi,
  ...systemAdminCouponsApi,
  ...systemAdminBillingSettingsApi,
  ...systemAdminQuotasApi,
  ...systemAdminBillingNotificationsApi,
  ...systemAdminReconciliationApi,
  ...systemAdminCacheApi,
  ...systemAdminDiagnosticsApi,
  ...systemAdminMessagingApi,
  ...systemAdminFeaturesApi,
};

export {
  systemAdminBillingOverviewApi,
  systemAdminSubscriptionsApi,
  systemAdminPlansApi,
  systemAdminPlanBuilderApi,
  systemAdminCatalogApi,
  systemAdminOverridesApi,
  systemAdminInvoicesApi,
  systemAdminTransactionsApi,
  systemAdminGatewaysApi,
  systemAdminDunningApi,
  systemAdminCouponsApi,
  systemAdminBillingSettingsApi,
  systemAdminQuotasApi,
  systemAdminBillingNotificationsApi,
  systemAdminReconciliationApi,
  systemAdminCacheApi,
  systemAdminDiagnosticsApi,
  systemAdminMessagingApi,
  systemAdminFeaturesApi,
};
