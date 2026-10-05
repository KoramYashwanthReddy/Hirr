import { storage } from '/js/core/storage.js';

export const companyRegisterApi = {
    async registerCompany(data) {
        const response = await fetch('/api/company/register', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json'
            },
            body: JSON.stringify(data)
        });
        const result = await response.json();
        if (!response.ok) {
            throw new Error(result.message || 'Company registration failed');
        }
        if (result && result.success && result.data) {
            const tokenVal = result.data.token || result.data.accessToken;
            if (tokenVal) {
                storage.setToken(tokenVal);
                localStorage.setItem('hyrr_access_token', tokenVal);
                localStorage.setItem('auth_token', tokenVal);
                localStorage.setItem('token', tokenVal);
            }
            if (result.data.user) storage.setUser(result.data.user);
        }
        return result;
    },

    async registerCompanyMultipart(formData) {
        const response = await fetch('/api/company/register', {
            method: 'POST',
            body: formData
        });
        const result = await response.json();
        if (!response.ok) {
            throw new Error(result.message || 'Company registration failed');
        }
        if (result && result.success && result.data) {
            const tokenVal = result.data.token || result.data.accessToken;
            if (tokenVal) {
                storage.setToken(tokenVal);
                localStorage.setItem('hyrr_access_token', tokenVal);
                localStorage.setItem('auth_token', tokenVal);
                localStorage.setItem('token', tokenVal);
            }
            if (result.data.user) storage.setUser(result.data.user);
        }
        return result;
    },

    async sendOtp(email) {
        const response = await fetch('/api/company/register/send-otp', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email })
        });
        const result = await response.json();
        if (!response.ok) {
            throw new Error(result.message || 'Failed to send OTP verification code');
        }
        return result;
    },

    async verifyOtp(email, otpCode) {
        const response = await fetch('/api/company/register/verify-otp', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email, otpCode })
        });
        const result = await response.json();
        if (!response.ok) {
            throw new Error(result.message || 'Invalid verification code');
        }
        return result;
    },

    async changeEmail(sessionToken) {
        const response = await fetch(`/api/company/register/change-email?sessionToken=${encodeURIComponent(sessionToken || '')}`, {
            method: 'POST'
        });
        const result = await response.json();
        return result;
    },

    async checkDomain(email, website) {
        const response = await fetch(`/api/company/register/check-domain?email=${encodeURIComponent(email)}&website=${encodeURIComponent(website)}`, {
            method: 'GET'
        });
        const result = await response.json();
        if (!response.ok) {
            throw new Error(result.message || 'Domain check failed');
        }
        return result;
    }
};

export const landingApi = companyRegisterApi;
