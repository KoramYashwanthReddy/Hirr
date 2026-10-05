export const profileApi = {
    async getProfile() {
        return {
            companyName: 'HirrApp Technologies',
            industry: 'Software & Information Technology',
            website: 'https://hirrapp.com',
            about: 'HirrApp is an AI-powered talent acquisition platform enabling automated recruitment, candidate evaluation, and streamlined hiring workflows.'
        };
    },
    async saveProfile(data) {
        return { success: true, data };
    }
};
