import { httpClient } from '/js/api/http-client.js';
import { storage } from '/js/core/storage.js';

export const companyRegisterApi = {
    async registerCompany(data) {
        const result = await httpClient.post('/api/company/register', data);
        if (result && result.success && result.data) {
            const tokenVal = result.data.token || result.data.accessToken;
            if (tokenVal) {
                storage.setToken(tokenVal);
            }
            if (result.data.user) storage.setUser(result.data.user);
        }
        return result;
    },

    async registerCompanyMultipart(formData) {
        const result = await httpClient.upload('/api/company/register', formData);
        if (result && result.success && result.data) {
            const tokenVal = result.data.token || result.data.accessToken;
            if (tokenVal) {
                storage.setToken(tokenVal);
            }
            if (result.data.user) storage.setUser(result.data.user);
        }
        return result;
    },

    async sendOtp(email) {
        return await httpClient.post('/api/company/register/send-otp', { email });
    },

    async verifyOtp(email, otpCode) {
        return await httpClient.post('/api/company/register/verify-otp', { email, otpCode });
    },

    async changeEmail(sessionToken) {
        return await httpClient.post('/api/company/register/change-email', null, {
            params: { sessionToken: sessionToken || '' }
        });
    },

    async checkDomain(email, website) {
        return await httpClient.get('/api/company/register/check-domain', {
            params: { email, website }
        });
    }
};

export const landingApi = companyRegisterApi;
