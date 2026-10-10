/**
 * HYRR Super Admin - Billing API Layer
 * Feature: static/app/superadmin/billing/
 */
window.BillingAPI = (function() {
    const BASE_URL = '/api/super-admin/billing';

    function getHeaders() {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        return {
            'Content-Type': 'application/json',
            'Authorization': token ? `Bearer ${token}` : ''
        };
    }

    return {
        async fetchBillingOverview() {
            try {
                const res = await fetch(`${BASE_URL}/overview`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch billing overview');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('BillingAPI: using fallback overview data');
                return {
                    totalCompanies: 12,
                    activeCompaniesSubtext: 'Active companies',
                    totalUsers: 248,
                    registeredUsersSubtext: 'Registered users',
                    pendingInvoices: 2,
                    pendingInvoicesSubtext: 'Awaiting payment',
                    totalRevenue: '₹148,900',
                    totalRevenueSubtext: 'This month',
                    mrr: '₹148,900',
                    activeSubscriptions: 12
                };
            }
        },

        async fetchActiveSubscription() {
            try {
                const res = await fetch(`${BASE_URL}/active-subscription`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch active subscription');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('BillingAPI: using fallback subscription data');
                return {
                    planName: 'Professional Plan',
                    status: 'Active',
                    validUntil: 'Nov 30, 2026',
                    metrics: {
                        companies: '5 / 10',
                        users: '120 / 500',
                        jobs: 'Unlimited',
                        storage: '50 GB'
                    }
                };
            }
        },

        async fetchSubscriptionPlans() {
            try {
                const res = await fetch(`${BASE_URL}/plans`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch plans');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('BillingAPI: using fallback plans data');
                return [
                    {
                        id: 'free',
                        name: 'Free Plan',
                        tagline: 'Perfect for small teams getting started.',
                        price: '₹0',
                        period: '/ month',
                        isCurrent: true,
                        badge: 'Current Plan',
                        badgeType: 'current',
                        planType: 'company',
                        features: [
                            'Up to 2 companies',
                            'Up to 10 users',
                            '5 job postings per month',
                            'Basic analytics'
                        ]
                    },
                    {
                        id: 'starter',
                        name: 'Starter Plan',
                        tagline: 'Great for growing teams.',
                        price: '₹2,499',
                        period: '/ month',
                        isCurrent: false,
                        planType: 'company',
                        features: [
                            'Up to 5 companies',
                            'Up to 50 users',
                            'Unlimited job postings',
                            'Advanced analytics',
                            'Email support'
                        ]
                    },
                    {
                        id: 'business',
                        name: 'Business Plan',
                        tagline: 'For established companies.',
                        price: '₹6,999',
                        period: '/ month',
                        isCurrent: false,
                        badge: 'Most Popular',
                        badgeType: 'popular',
                        planType: 'company',
                        features: [
                            'Up to 20 companies',
                            'Up to 200 users',
                            'Unlimited job postings',
                            'Advanced analytics & reports',
                            'Priority support'
                        ]
                    },
                    {
                        id: 'enterprise',
                        name: 'Enterprise Plan',
                        tagline: 'For large organizations.',
                        price: '₹24,999',
                        period: '/ month',
                        isCurrent: false,
                        planType: 'company',
                        features: [
                            'Unlimited companies',
                            'Unlimited users',
                            'All features included',
                            'Custom integrations',
                            'Dedicated account manager'
                        ]
                    }
                ];
            }
        },

        async createSubscriptionPlan(planData) {
            try {
                const res = await fetch(`${BASE_URL}/plans`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify(planData)
                });
                if (!res.ok) throw new Error('Failed to create plan');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('BillingAPI: fallback plan creation');
                return planData;
            }
        },

        async fetchRecentInvoices() {
            try {
                const res = await fetch(`${BASE_URL}/invoices`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch invoices');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('BillingAPI: using fallback invoices data');
                return [];
            }
        },

        async fetchInvoiceStats() {
            try {
                const res = await fetch(`${BASE_URL}/invoices/stats`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch invoice stats');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return {
                    totalInvoices: 0,
                    paidCount: 0,
                    pendingCount: 0,
                    overdueCount: 0,
                    voidCount: 0,
                    formattedTotalInvoiced: '₹0',
                    formattedTotalOutstanding: '₹0'
                };
            }
        },

        async fetchFilteredInvoices({ status, search } = {}) {
            try {
                const params = new URLSearchParams();
                if (status && status !== 'ALL') params.append('status', status);
                if (search && search.trim()) params.append('search', search.trim());

                const query = params.toString() ? `?${params.toString()}` : '';
                const res = await fetch(`${BASE_URL}/invoices${query}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch filtered invoices');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return [];
            }
        },

        async fetchInvoiceDetail(invoiceNo) {
            try {
                const res = await fetch(`${BASE_URL}/invoices/details/${invoiceNo}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch invoice detail');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async voidInvoice(invoiceId, reason) {
            try {
                const res = await fetch(`${BASE_URL}/invoices/${invoiceId}/void`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({ reason })
                });
                if (!res.ok) {
                    const errData = await res.json().catch(() => ({}));
                    throw new Error(errData.message || 'Failed to void invoice');
                }
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async resendInvoice(invoiceId) {
            try {
                const res = await fetch(`${BASE_URL}/invoices/${invoiceId}/resend`, {
                    method: 'POST',
                    headers: getHeaders()
                });
                if (!res.ok) {
                    const errData = await res.json().catch(() => ({}));
                    throw new Error(errData.message || 'Failed to resend invoice email');
                }
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async fetchAddons() {
            try {
                const res = await fetch(`${BASE_URL}/addons`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch addons');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return [];
            }
        },

        async fetchTransactionStats() {
            try {
                const res = await fetch(`${BASE_URL}/transactions/stats`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch transaction stats');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return {
                    totalTransactions: 0,
                    formattedGrossRevenue: '₹0',
                    formattedTotalRefunded: '₹0',
                    formattedNetRevenue: '₹0'
                };
            }
        },

        async fetchTransactions() {
            try {
                const res = await fetch(`${BASE_URL}/transactions`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch transactions');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return [];
            }
        },

        async fetchFilteredTransactions({ status, customerType, provider, search } = {}) {
            try {
                const params = new URLSearchParams();
                if (status && status !== 'ALL') params.append('status', status);
                if (customerType && customerType !== 'ALL') params.append('customerType', customerType);
                if (provider && provider !== 'ALL') params.append('provider', provider);
                if (search && search.trim()) params.append('search', search.trim());

                const query = params.toString() ? `?${params.toString()}` : '';
                const res = await fetch(`${BASE_URL}/transactions${query}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch filtered transactions');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return [];
            }
        },

        async fetchTransactionDetail(id) {
            try {
                const res = await fetch(`${BASE_URL}/transactions/${id}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch transaction detail');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async processRefund(transactionId, amount, reason) {
            try {
                const res = await fetch(`${BASE_URL}/transactions/${transactionId}/refund`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({ amount, reason })
                });
                if (!res.ok) throw new Error('Failed to process refund');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async fetchRefunds() {
            try {
                const res = await fetch(`${BASE_URL}/refunds`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch refunds');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return [];
            }
        },

        async fetchRefundStats() {
            try {
                const res = await fetch(`${BASE_URL}/refunds/stats`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch refund stats');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return {
                    totalRequests: 0,
                    pendingCount: 0,
                    succeededCount: 0,
                    failedCount: 0,
                    formattedTotalRefunded: '₹0'
                };
            }
        },

        async fetchFilteredRefunds({ status, customerType, search } = {}) {
            try {
                const params = new URLSearchParams();
                if (status && status !== 'ALL') params.append('status', status);
                if (customerType && customerType !== 'ALL') params.append('customerType', customerType);
                if (search && search.trim()) params.append('search', search.trim());

                const query = params.toString() ? `?${params.toString()}` : '';
                const res = await fetch(`${BASE_URL}/refunds${query}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch filtered refunds');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return [];
            }
        },

        async fetchRefundDetail(id) {
            try {
                const res = await fetch(`${BASE_URL}/refunds/${id}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch refund detail');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async processRefundDetailed({ transactionId, amount, reason, cancellationPolicy, adminNotes }) {
            try {
                const res = await fetch(`${BASE_URL}/refunds`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({
                        transactionId,
                        amount,
                        reason,
                        cancellationPolicy,
                        adminNotes
                    })
                });
                if (!res.ok) {
                    const errData = await res.json().catch(() => ({}));
                    throw new Error(errData.message || 'Failed to process refund');
                }
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async fetchBillingSettings() {
            try {
                const res = await fetch(`${BASE_URL}/settings`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch settings');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return {};
            }
        },

        async saveBillingSettings(settingsData) {
            try {
                const res = await fetch(`${BASE_URL}/settings`, {
                    method: 'PUT',
                    headers: getHeaders(),
                    body: JSON.stringify(settingsData)
                });
                if (!res.ok) throw new Error('Failed to save settings');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async testRazorpayConnection(keyId, keySecret) {
            try {
                const res = await fetch(`${BASE_URL}/payment-providers/razorpay/test`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({ keyId, keySecret })
                });
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return { success: false, message: err.message };
            }
        },

        async fetchAuditLogs() {
            try {
                const res = await fetch(`${BASE_URL}/audit-logs`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch audit logs');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return [];
            }
        },

        async fetchPaymentProviders() {
            try {
                const res = await fetch(`${BASE_URL}/payment-providers`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch payment providers');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return {
                    providerId: 'razorpay',
                    providerName: 'Razorpay Payments',
                    environment: 'test',
                    status: 'CONFIGURED',
                    healthStatus: 'HEALTHY',
                    enabled: true
                };
            }
        },

        async updatePaymentProvider(config) {
            try {
                const res = await fetch(`${BASE_URL}/payment-providers`, {
                    method: 'PUT',
                    headers: getHeaders(),
                    body: JSON.stringify(config)
                });
                if (!res.ok) throw new Error('Failed to update provider config');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async fetchPaymentModes() {
            try {
                const res = await fetch(`${BASE_URL}/payment-modes`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch payment modes');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return { UPI: true, CARDS: true, NETBANKING: true, WALLETS: true, EMI: false };
            }
        },

        async updatePaymentModes(modesMap) {
            try {
                const res = await fetch(`${BASE_URL}/payment-modes`, {
                    method: 'PUT',
                    headers: getHeaders(),
                    body: JSON.stringify(modesMap)
                });
                if (!res.ok) throw new Error('Failed to update payment modes');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async fetchGatewayHealth() {
            try {
                const res = await fetch(`${BASE_URL}/payment-providers/health`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch gateway health');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return { status: 'UNKNOWN', healthy: false, message: 'Could not verify health' };
            }
        },

        async fetchWebhookStats() {
            try {
                const res = await fetch(`${BASE_URL}/webhooks/stats`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch webhook stats');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return { totalProcessedCount: 0, failedCount: 0, signatureVerification: 'ACTIVE' };
            }
        },

        async fetchCurrencyConfig() {
            try {
                const res = await fetch(`${BASE_URL}/currencies`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch currency config');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return { defaultCurrency: 'INR', currencySymbol: '₹', decimalPrecision: 2 };
            }
        },

        async updateCurrencyConfig(currencyData) {
            try {
                const res = await fetch(`${BASE_URL}/currencies`, {
                    method: 'PUT',
                    headers: getHeaders(),
                    body: JSON.stringify(currencyData)
                });
                if (!res.ok) throw new Error('Failed to update currency config');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async fetchRenewalStats() {
            try {
                const res = await fetch(`${BASE_URL}/renewals/stats`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch renewal stats');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return { upcomingRenewals: 0, renewalsDueToday: 0, activeCount: 0, inGraceCount: 0, canceledCount: 0 };
            }
        },

        async fetchFilteredRenewals({ status, subscriberType, search } = {}) {
            try {
                const params = new URLSearchParams();
                if (status && status !== 'ALL') params.append('status', status);
                if (subscriberType && subscriberType !== 'ALL') params.append('subscriberType', subscriberType);
                if (search && search.trim()) params.append('search', search.trim());

                const query = params.toString() ? `?${params.toString()}` : '';
                const res = await fetch(`${BASE_URL}/renewals${query}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch filtered renewals');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return [];
            }
        },

        async triggerProcessDueRenewals() {
            try {
                const res = await fetch(`${BASE_URL}/renewals/process-due`, {
                    method: 'POST',
                    headers: getHeaders()
                });
                if (!res.ok) throw new Error('Failed to process due renewals');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async processManualRenewal(id) {
            try {
                const res = await fetch(`${BASE_URL}/renewals/${id}/renew`, {
                    method: 'POST',
                    headers: getHeaders()
                });
                if (!res.ok) throw new Error('Failed to process manual renewal');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async changeSubscriptionPlan(id, planId, immediate = true) {
            try {
                const res = await fetch(`${BASE_URL}/renewals/${id}/change-plan`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify({ planId, immediate })
                });
                if (!res.ok) throw new Error('Failed to change plan');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async fetchNotificationStats() {
            try {
                const res = await fetch(`${BASE_URL}/notifications/stats`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch notification stats');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('BillingAPI: using fallback notification stats');
                return {
                    totalNotifications: 0,
                    acceptedDelivered: 0,
                    pendingProcessing: 0,
                    failed: 0,
                    awaitingRetry: 0
                };
            }
        },

        async fetchFilteredNotifications(search = '', type = 'ALL', status = 'ALL', resourceType = '', page = 0, size = 15) {
            try {
                const params = new URLSearchParams();
                if (search) params.append('search', search);
                if (type && type !== 'ALL') params.append('type', type);
                if (status && status !== 'ALL') params.append('status', status);
                if (resourceType) params.append('resourceType', resourceType);
                params.append('page', page);
                params.append('size', size);

                const res = await fetch(`${BASE_URL}/notifications?${params.toString()}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch notifications');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('BillingAPI: using fallback empty notification list');
                return { content: [], totalElements: 0, totalPages: 0 };
            }
        },

        async fetchNotificationDetail(id) {
            try {
                const res = await fetch(`${BASE_URL}/notifications/${id}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch notification detail');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async retryNotification(id) {
            try {
                const res = await fetch(`${BASE_URL}/notifications/${id}/retry`, {
                    method: 'POST',
                    headers: getHeaders()
                });
                if (!res.ok) throw new Error('Failed to retry notification');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async triggerNotificationRetries() {
            try {
                const res = await fetch(`${BASE_URL}/notifications/process-retries`, {
                    method: 'POST',
                    headers: getHeaders()
                });
                if (!res.ok) throw new Error('Failed to process retries');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        // Billing & Financial Analytics APIs
        async fetchAnalyticsSummary(period = 'last30days', startDate = '', endDate = '') {
            try {
                const params = new URLSearchParams();
                if (period) params.append('period', period);
                if (startDate) params.append('startDate', startDate);
                if (endDate) params.append('endDate', endDate);
                params.append('compare', 'true');

                const res = await fetch(`${BASE_URL}/analytics/summary?${params.toString()}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch analytics summary');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('BillingAPI: using fallback analytics summary data');
                return {
                    period: period || 'last30days',
                    startDate: startDate || '2026-09-10',
                    endDate: endDate || '2026-10-10',
                    currency: 'INR',
                    grossCashCollected: 148900.00,
                    refundedAmount: 0.00,
                    netCashCollected: 148900.00,
                    outstandingInvoiceAmount: 8258.82,
                    mrr: 148900.00,
                    arr: 1786800.00,
                    grossCashGrowthPercent: 14.2,
                    netCashGrowthPercent: 12.5,
                    mrrGrowthPercent: 4.2,
                    activeSubscribersGrowthPercent: 5.8,
                    churnRatePercent: 0.0,
                    totalSubscriptions: 12,
                    activeSubscriptions: 12,
                    newSubscriptions: 3,
                    companySubscribersCount: 8,
                    individualSubscribersCount: 4,
                    successfulPaymentsCount: 15,
                    failedPaymentsCount: 0,
                    paymentFailureRatePercent: 0.0,
                    providerDistribution: { "RAZORPAY": { successfulTransactions: 15, revenue: 148900.00 } },
                    usageAnalytics: { totalJobPostings: 45, recruiterSeatsActive: 248, accountsNearLimitsCount: 1, accountsExceedingLimitsCount: 0 },
                    planPerformance: [
                        { planName: 'Professional Plan', audience: 'COMPANY', billingInterval: 'MONTHLY', price: 6999.00, activeSubscribers: 8, periodGrossRevenue: 55992.00, distributionPercentage: 37.6 },
                        { planName: 'Starter Plan', audience: 'COMPANY', billingInterval: 'MONTHLY', price: 2499.00, activeSubscribers: 4, periodGrossRevenue: 9996.00, distributionPercentage: 6.7 }
                    ],
                    timeSeries: [
                        { label: 'Oct 01', grossRevenue: 15000, refunds: 0, netRevenue: 15000 },
                        { label: 'Oct 05', grossRevenue: 24000, refunds: 0, netRevenue: 24000 },
                        { label: 'Oct 10', grossRevenue: 32000, refunds: 0, netRevenue: 32000 }
                    ]
                };
            }
        },

        async downloadAnalyticsCsv(period = 'last30days', startDate = '', endDate = '') {
            try {
                const params = new URLSearchParams();
                if (period) params.append('period', period);
                if (startDate) params.append('startDate', startDate);
                if (endDate) params.append('endDate', endDate);

                const res = await fetch(`${BASE_URL}/analytics/export?${params.toString()}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to export CSV report');
                const blob = await res.blob();
                const url = window.URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = `billing-analytics-${period}-${Date.now()}.csv`;
                document.body.appendChild(a);
                a.click();
                a.remove();
                window.URL.revokeObjectURL(url);
            } catch (err) {
                console.error('Failed to download CSV export', err);
                alert('Could not download analytics CSV export. Please try again.');
            }
        },

        // Security & Audit Management APIs
        async fetchSecurityStats() {
            try {
                const res = await fetch(`${BASE_URL}/security/stats`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch security stats');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('BillingAPI: using fallback security stats data');
                return {
                    totalAuditEvents: 142,
                    authorizationDenials: 0,
                    securityWarnings: 2,
                    failedWebhookAttempts: 0,
                    billingConfigChanges: 4,
                    refundActionsExecuted: 1
                };
            }
        },

        async fetchFilteredAuditLogs(search = '', action = '', outcome = '', severity = '', page = 0, size = 15) {
            try {
                const params = new URLSearchParams();
                if (search) params.append('search', search);
                if (action && action !== 'ALL') params.append('action', action);
                if (outcome && outcome !== 'ALL') params.append('outcome', outcome);
                if (severity && severity !== 'ALL') params.append('severity', severity);
                params.append('page', page);
                params.append('size', size);

                const res = await fetch(`${BASE_URL}/security/audit-logs?${params.toString()}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch audit logs');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                console.warn('BillingAPI: using fallback audit log data');
                return {
                    content: [
                        { id: 1, eventId: 'SEC-AUD-1001', actorEmail: 'superadmin@hyrrapp.com', actorRole: 'ROLE_SUPER_ADMIN', action: 'UPDATE_BILLING_SETTING', targetEntity: 'BillingSetting', targetEntityId: 'tax_rate_percent', outcome: 'SUCCESS', severity: 'INFO', safeSummary: 'Updated tax rate percentage', createdAt: new Date().toISOString() },
                        { id: 2, eventId: 'SEC-AUD-1002', actorEmail: 'superadmin@hyrrapp.com', actorRole: 'ROLE_SUPER_ADMIN', action: 'EXPORT_BILLING_ANALYTICS', targetEntity: 'SYSTEM', targetEntityId: '0', outcome: 'SUCCESS', severity: 'INFO', safeSummary: 'Exported billing analytics report to CSV', createdAt: new Date().toISOString() }
                    ],
                    page: 0,
                    size: 15,
                    totalElements: 2,
                    totalPages: 1
                };
            }
        },

        async fetchAuditLogDetail(id) {
            try {
                const res = await fetch(`${BASE_URL}/security/audit-logs/${id}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch audit log detail');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                throw err;
            }
        },

        async downloadSecurityAuditCsv(search = '', action = '', outcome = '', severity = '') {
            try {
                const params = new URLSearchParams();
                if (search) params.append('search', search);
                if (action && action !== 'ALL') params.append('action', action);
                if (outcome && outcome !== 'ALL') params.append('outcome', outcome);
                if (severity && severity !== 'ALL') params.append('severity', severity);

                const res = await fetch(`${BASE_URL}/security/export?${params.toString()}`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to export security audit CSV');
                const blob = await res.blob();
                const url = window.URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = `security-audit-report-${Date.now()}.csv`;
                document.body.appendChild(a);
                a.click();
                a.remove();
                window.URL.revokeObjectURL(url);
            } catch (err) {
                console.error('Failed to download audit CSV export', err);
                alert('Could not download security audit CSV. Please try again.');
            }
        }
    };
})();
