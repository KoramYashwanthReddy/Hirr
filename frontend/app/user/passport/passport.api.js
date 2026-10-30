import { api } from '/js/core/api.js';

export const passportApi = {
    getPassport() {
        return api.get('/api/v1/candidates/passport/me');
    },

    exportPassport() {
        return api.get('/api/v1/candidates/passport/export');
    },

    getCoverLetters() {
        return api.get('/api/v1/candidates/passport/cover-letters');
    },

    getCoverLetter(id) {
        return api.get(`/api/v1/candidates/passport/cover-letters/${id}`);
    },

    createCoverLetter(data) {
        return api.post('/api/v1/candidates/passport/cover-letters', data);
    },

    updateCoverLetter(id, data) {
        return api.put(`/api/v1/candidates/passport/cover-letters/${id}`, data);
    },

    deleteCoverLetter(id) {
        return api.delete(`/api/v1/candidates/passport/cover-letters/${id}`);
    },

    setDefaultCoverLetter(id) {
        return api.put(`/api/v1/candidates/passport/cover-letters/${id}/default`);
    },

    getReusableAnswers() {
        return api.get('/api/v1/candidates/passport/reusable-answers');
    },

    saveReusableAnswer(data) {
        return api.post('/api/v1/candidates/passport/reusable-answers', data);
    },

    deleteReusableAnswer(id) {
        return api.delete(`/api/v1/candidates/passport/reusable-answers/${id}`);
    },

    getPrefillKit(jobId) {
        return api.get(`/api/v1/candidates/kit/prefill?jobId=${jobId}`);
    }
};

