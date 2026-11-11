/**
 * Hirr Credits Wallet, Reward Status & Transaction History API Client (Module 76)
 *
 * Communicates with authoritative wallet, reward lifecycle, and immutable ledger history endpoints.
 * Never calculates, mutates, or fabricates balances in the frontend.
 */
export const creditsWalletApi = {

    getAuthHeaders(extraHeaders = {}) {
        let token = null;
        if (typeof localStorage !== 'undefined' && localStorage) {
            token = localStorage.getItem('hyrr_access_token')
                || localStorage.getItem('auth_token')
                || localStorage.getItem('token');
        }

        const headers = {
            'Content-Type': 'application/json',
            ...extraHeaders
        };
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        return headers;
    },

    async handleResponse(response) {
        if (!response.ok) {
            let errData = {};
            try {
                errData = await response.json();
            } catch (e) {
                // Ignore JSON parse error on non-JSON response
            }
            const error = new Error(errData.message || `HTTP ${response.status}: Request failed`);
            error.status = response.status;
            error.code = errData.errorCode || errData.code;
            throw error;
        }
        const contentType = response.headers.get('content-type') || '';
        if (contentType.includes('application/json')) {
            const body = await response.json();
            // Handle ApiResponse wrapper or raw Spring Page/DTO
            return body.data !== undefined ? body.data : body;
        }
        return response;
    },

    /**
     * Module 60: Retrieve authoritative individual wallet summary.
     */
    async getMyWalletSummary() {
        const response = await fetch('/api/v1/hirr-credit-wallets/me', {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    /**
     * Module 76: Retrieve candidate referral rewards and maturation statuses.
     */
    async getMyRewards({ status = 'ALL', page = 0, size = 10 } = {}) {
        const params = new URLSearchParams();
        if (status && status !== 'ALL') {
            params.append('status', status);
        }
        params.append('page', page);
        params.append('size', size);

        const response = await fetch(`/api/v1/hirr-credit-wallets/me/rewards?${params.toString()}`, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    /**
     * Module 72: Retrieve authoritative paginated ledger transactions.
     */
    async getTransactionHistory({
        displayCategory = null,
        direction = 'ALL',
        fromDate = null,
        toDate = null,
        searchKeyword = '',
        page = 0,
        size = 10
    } = {}) {
        const params = new URLSearchParams();
        if (displayCategory && displayCategory !== 'ALL') {
            params.append('displayCategory', displayCategory);
        }
        if (direction && direction !== 'ALL') {
            params.append('direction', direction);
        }
        if (fromDate) {
            params.append('fromDate', fromDate);
        }
        if (toDate) {
            params.append('toDate', toDate);
        }
        if (searchKeyword && searchKeyword.trim()) {
            params.append('searchKeyword', searchKeyword.trim());
        }
        params.append('page', page);
        params.append('size', size);

        const response = await fetch(`/api/v1/credit-history/transactions?${params.toString()}`, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    /**
     * Module 72: Retrieve authorized single transaction detail.
     */
    async getTransactionDetail(transactionReference) {
        if (!transactionReference) {
            throw new Error('Transaction reference is required');
        }
        const encodedRef = encodeURIComponent(transactionReference);
        const response = await fetch(`/api/v1/credit-history/transactions/${encodedRef}`, {
            method: 'GET',
            headers: this.getAuthHeaders()
        });
        return this.handleResponse(response);
    },

    /**
     * Module 72: Generate wallet statement summary for a specific period.
     */
    async generateStatement({
        periodType = 'LAST_30_DAYS',
        customStartDate = null,
        customEndDate = null,
        year = null,
        month = null,
        includeTransactions = true
    } = {}) {
        const payload = {
            periodType,
            includeTransactions
        };
        if (customStartDate) payload.customStartDate = customStartDate;
        if (customEndDate) payload.customEndDate = customEndDate;
        if (year) payload.year = year;
        if (month) payload.month = month;

        const response = await fetch('/api/v1/credit-history/statements', {
            method: 'POST',
            headers: this.getAuthHeaders(),
            body: JSON.stringify(payload)
        });
        return this.handleResponse(response);
    },

    /**
     * Module 72: Export wallet statement to downloadable CSV with formula-injection prevention.
     */
    async exportStatementCsv({
        periodType = 'LAST_30_DAYS',
        customStartDate = null,
        customEndDate = null,
        year = null,
        month = null
    } = {}) {
        const payload = {
            periodType,
            includeTransactions: true
        };
        if (customStartDate) payload.customStartDate = customStartDate;
        if (customEndDate) payload.customEndDate = customEndDate;
        if (year) payload.year = year;
        if (month) payload.month = month;

        const response = await fetch('/api/v1/credit-history/statements/export', {
            method: 'POST',
            headers: this.getAuthHeaders({ 'Accept': 'text/csv' }),
            body: JSON.stringify(payload)
        });

        if (!response.ok) {
            let errorMsg = `HTTP ${response.status}: Statement export failed`;
            try {
                const errJson = await response.json();
                if (errJson && errJson.message) errorMsg = errJson.message;
            } catch (e) {
                // Ignored
            }
            const err = new Error(errorMsg);
            err.status = response.status;
            throw err;
        }

        return await response.blob();
    }
};
