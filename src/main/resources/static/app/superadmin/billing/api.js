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
                    totalCompanies: 0,
                    activeCompaniesSubtext: 'Active companies',
                    totalUsers: 0,
                    registeredUsersSubtext: 'Registered users',
                    pendingInvoices: 0,
                    pendingInvoicesSubtext: 'Awaiting payment',
                    totalRevenue: '₹0',
                    totalRevenueSubtext: 'This month',
                    mrr: '₹0',
                    activeSubscriptions: 0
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
                    planName: 'No Active Subscription',
                    status: 'Inactive',
                    validUntil: '-',
                    metrics: {
                        companies: '0 / 0',
                        users: '0 / 0',
                        jobs: '0',
                        storage: '0 GB'
                    }
                };
            }
        },

        async fetchSubscriptionPlans() {
            let apiPlans = [];
            try {
                const res = await fetch(`${BASE_URL}/plans`, { headers: getHeaders() });
                if (res.ok) {
                    const data = await res.json();
                    apiPlans = data.data || data || [];
                }
            } catch (err) {
                console.warn('BillingAPI: using fallback plans data');
            }

            const normalize = (p) => {
                let features = [];
                if (Array.isArray(p.features)) {
                    features = p.features;
                } else if (typeof p.featuresJson === 'string') {
                    try { features = JSON.parse(p.featuresJson); } catch (e) { features = []; }
                }
                const isUser = p.audience === 'INDIVIDUAL_USER' || p.planType === 'user' || p.planType === 'candidate';
                const isAddon = p.planType === 'addon';
                const planType = isUser ? 'user' : (isAddon ? 'addon' : 'company');

                let priceStr = p.priceFormatted || p.price;
                if (typeof p.price === 'number' || (typeof p.price === 'string' && !p.price.includes('₹') && !p.price.includes('$'))) {
                    priceStr = '₹' + Number(p.price).toLocaleString('en-IN');
                }

                return {
                    id: p.code || String(p.id || 'plan-' + Math.random()),
                    dbId: p.id,
                    name: p.name,
                    code: p.code || (p.name || '').toLowerCase().replace(/[^a-z0-9]+/g, '-'),
                    tagline: p.description || p.tagline || 'Subscription tier',
                    description: p.description || p.tagline || 'Subscription tier',
                    price: priceStr || '₹0',
                    numericPrice: parseFloat(p.price) || 0,
                    period: p.billingInterval === 'ANNUAL' ? '/ year' : '/ month',
                    billingInterval: p.billingInterval || 'MONTHLY',
                    audience: p.audience || (isUser ? 'INDIVIDUAL_USER' : 'COMPANY'),
                    planType: planType,
                    isCurrent: !!p.isCurrent,
                    badge: p.badge || (p.isCurrent ? 'ACTIVE' : (p.status === 'ACTIVE' ? '' : p.status)),
                    status: p.status || 'ACTIVE',
                    trialPeriodDays: p.trialPeriodDays || 0,
                    features: features.length > 0 ? features : ['Full platform access']
                };
            };

            const planMap = new Map();
            if (Array.isArray(apiPlans) && apiPlans.length > 0) {
                apiPlans.forEach(p => planMap.set(p.code || p.name, normalize(p)));
            }

            // Merge with any custom plans created in this session, excluding legacy hardcoded ones
            try {
                const legacyCodes = ['free', 'starter', 'business', 'enterprise', 'career-pro', 'executive-pro'];
                const local = localStorage.getItem('hyrr_subscription_plans');
                if (local) {
                    const parsed = JSON.parse(local);
                    if (Array.isArray(parsed)) {
                        const cleanParsed = parsed.filter(p => {
                            if (!p || !p.name) return false;
                            const c = (p.code || String(p.id || '')).toLowerCase();
                            return !legacyCodes.includes(c);
                        });
                        if (cleanParsed.length !== parsed.length) {
                            localStorage.setItem('hyrr_subscription_plans', JSON.stringify(cleanParsed));
                        }
                        cleanParsed.forEach(p => {
                            if (p && p.name && !planMap.has(p.code || p.name)) {
                                planMap.set(p.code || p.name, normalize(p));
                            }
                        });
                    }
                }
            } catch (e) {}

            return Array.from(planMap.values());
        },

        async createSubscriptionPlan(planData) {
            let created = null;
            try {
                const res = await fetch(`${BASE_URL}/plans`, {
                    method: 'POST',
                    headers: getHeaders(),
                    body: JSON.stringify(planData)
                });
                if (res.ok) {
                    const data = await res.json();
                    created = data.data || data;
                }
            } catch (err) {
                console.warn('BillingAPI: fallback plan creation', err);
            }

            const planToSave = created || planData;
            try {
                const raw = localStorage.getItem('hyrr_subscription_plans');
                const list = raw ? JSON.parse(raw) : [];
                list.unshift(planToSave);
                localStorage.setItem('hyrr_subscription_plans', JSON.stringify(list));
                window.dispatchEvent(new CustomEvent('hyrr-plan-created', { detail: planToSave }));
            } catch (e) {}

            return planToSave;
        },

        async deleteSubscriptionPlan(planId) {
            try {
                const res = await fetch(`${BASE_URL}/plans/${planId}`, {
                    method: 'DELETE',
                    headers: getHeaders()
                });
                if (!res.ok) {
                    const errData = await res.json().catch(() => ({}));
                    console.warn('BillingAPI: server delete response', errData);
                }
            } catch (err) {
                console.warn('BillingAPI: error deleting plan on server', err);
            }
            try {
                const raw = localStorage.getItem('hyrr_subscription_plans');
                if (raw) {
                    const list = JSON.parse(raw);
                    const filtered = list.filter(p => String(p.id) !== String(planId) && String(p.dbId) !== String(planId) && p.code !== String(planId));
                    localStorage.setItem('hyrr_subscription_plans', JSON.stringify(filtered));
                }
                window.dispatchEvent(new CustomEvent('hyrr-plan-deleted', { detail: { id: planId } }));
            } catch (e) {}
            return true;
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

        async fetchTenantQuotas() {
            try {
                const res = await fetch(`${BASE_URL}/quotas`, { headers: getHeaders() });
                if (!res.ok) throw new Error('Failed to fetch quotas');
                const data = await res.json();
                return data.data || data;
            } catch (err) {
                return [];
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
                    startDate: startDate || '',
                    endDate: endDate || '',
                    currency: 'INR',
                    grossCashCollected: 0.00,
                    refundedAmount: 0.00,
                    netCashCollected: 0.00,
                    outstandingInvoiceAmount: 0.00,
                    mrr: 0.00,
                    arr: 0.00,
                    grossCashGrowthPercent: 0.0,
                    netCashGrowthPercent: 0.0,
                    mrrGrowthPercent: 0.0,
                    activeSubscribersGrowthPercent: 0.0,
                    churnRatePercent: 0.0,
                    totalSubscriptions: 0,
                    activeSubscriptions: 0,
                    newSubscriptions: 0,
                    companySubscribersCount: 0,
                    individualSubscribersCount: 0,
                    successfulPaymentsCount: 0,
                    failedPaymentsCount: 0,
                    paymentFailureRatePercent: 0.0,
                    providerDistribution: {},
                    usageAnalytics: { totalJobPostings: 0, recruiterSeatsActive: 0, accountsNearLimitsCount: 0, accountsExceedingLimitsCount: 0 },
                    planPerformance: [],
                    timeSeries: []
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
                    totalAuditEvents: 0,
                    authorizationDenials: 0,
                    securityWarnings: 0,
                    failedWebhookAttempts: 0,
                    billingConfigChanges: 0,
                    refundActionsExecuted: 0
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
                    content: [],
                    page: 0,
                    size: 15,
                    totalElements: 0,
                    totalPages: 0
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
