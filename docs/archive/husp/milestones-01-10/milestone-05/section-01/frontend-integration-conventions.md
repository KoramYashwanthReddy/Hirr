# MODULE 05: FRONTEND INTEGRATION CONVENTIONS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Architectural Frontend Standard

In accordance with Section 2 of Canonical Project Context:
- **No Heavy Frameworks**: HirrApp strictly uses **HTML5, CSS3, and Vanilla JavaScript**.
- **Centralized HTTP Client**: All search API calls must traverse `frontend/js/core/api-client.js` or `frontend/js/api/http-client.js`.
- **Zero Raw Fetch Sprawl**: Components must not perform direct, un-instrumented `window.fetch()` calls.

---

## 2. Standard Search API Client Implementation

```javascript
import { apiClient } from '/js/core/api-client.js';

export const searchApi = {
    /**
     * Executes unified global search across jobs, companies, and candidates.
     */
    async search(params = {}) {
        const queryParams = new URLSearchParams();
        if (params.q) queryParams.set('q', params.q);
        if (params.category) queryParams.set('category', params.category);
        if (params.location) queryParams.set('location', params.location);
        if (params.workMode) queryParams.set('workMode', params.workMode);
        if (params.employmentType) queryParams.set('employmentType', params.employmentType);
        if (params.experienceLevel) queryParams.set('experienceLevel', params.experienceLevel);
        if (params.salaryMin != null) queryParams.set('salaryMin', String(params.salaryMin));
        if (params.salaryMax != null) queryParams.set('salaryMax', String(params.salaryMax));
        if (params.skills) queryParams.set('skills', params.skills);
        if (params.sort) queryParams.set('sort', params.sort);
        queryParams.set('page', String(params.page || 0));
        queryParams.set('size', String(params.size || 20));

        return await apiClient.request(`/api/v1/search?${queryParams.toString()}`);
    },

    /**
     * Fetches typeahead query suggestions.
     */
    async getSuggestions(query) {
        if (!query || query.trim().length === 0) return { data: { suggestions: [] } };
        return await apiClient.request(`/api/v1/search/suggestions?q=${encodeURIComponent(query)}`);
    },

    /**
     * Fetches search facet buckets.
     */
    async getFacets(companyId = null) {
        const url = companyId ? `/api/v1/search/facets?companyId=${companyId}` : '/api/v1/search/facets';
        return await apiClient.request(url);
    }
};
```

---

## 3. UI State & Stale-Response Protection

1. **Request Cancellation**: Use `AbortController` in typeahead inputs to cancel pending in-flight requests when the user types subsequent keystrokes.
2. **Debounce Interval**: 250ms debounce on suggestion inputs to prevent server query flooding.
3. **XSS Prevention**: Never insert search result strings via `element.innerHTML = result.title`. Always use `element.textContent` or safe DOM builders.

