/* ==========================================================================
   API DOCUMENTATION API CLIENT MODULE
   ========================================================================== */

export const adminApiDocsApi = {
    /**
     * Fetch API Documentation Topic
     */
    async getApiDocumentation(topic = 'overview') {
        try {
            const response = await fetch(`/api/app/admin/api-docs?topic=${encodeURIComponent(topic)}`);
            if (!response.ok) throw new Error('Failed to fetch API documentation');
            return await response.json();
        } catch (error) {
            console.warn('[ApiDocsAPI] getApiDocumentation error:', error);
            return null;
        }
    },

    /**
     * Execute Sandbox Request
     */
    async executeSandboxRequest(method, url, headers = {}, body = null) {
        try {
            const options = {
                method,
                headers: {
                    'Content-Type': 'application/json',
                    ...headers
                }
            };
            if (body && ['POST', 'PUT', 'PATCH'].includes(method.toUpperCase())) {
                options.body = typeof body === 'string' ? body : JSON.stringify(body);
            }
            const response = await fetch(url, options);
            const data = await response.json();
            return {
                ok: response.ok,
                status: response.status,
                statusText: response.statusText,
                data
            };
        } catch (error) {
            console.warn('[ApiDocsAPI] executeSandboxRequest error:', error);
            throw error;
        }
    }
};

if (typeof window !== 'undefined') {
    window.adminApiDocsApi = adminApiDocsApi;
}
