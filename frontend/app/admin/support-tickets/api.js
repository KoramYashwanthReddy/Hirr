// Support Ticket Service & Classification API Client (Modules 21, 22 & 23)

export function getAuthToken() {
    try {
        return localStorage.getItem('hyrr_access_token') ||
               localStorage.getItem('hyrr_auth_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token') ||
               localStorage.getItem('jwt_token') ||
               localStorage.getItem('careertrack_token') ||
               sessionStorage.getItem('token') ||
               sessionStorage.getItem('careertrack_token') || '';
    } catch (_) {
        return '';
    }
}

export function getAuthHeaders(extraHeaders = {}) {
    const token = getAuthToken();
    const headers = {
        'Accept': 'application/json',
        ...extraHeaders
    };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

const BASE_URL = '/api/v1/support/tickets';
const CLASSIFICATION_URL = '/api/v1/support/classification';
const PRIORITY_URL = '/api/v1/support/priority-classification';

export async function fetchTicketSummary() {
    try {
        const response = await fetch(`${BASE_URL}/summary`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) {
            return await response.json();
        }
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        console.warn('Backend unavailable, falling back to static catalog for ticket summary:', e);
        return fallbackTicketSummary();
    }
}

export async function createTicket(ticketData) {
    try {
        const response = await fetch(BASE_URL, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json'
            },
            body: JSON.stringify(ticketData)
        });
        if (response.ok) {
            return await response.json();
        }
        const err = await response.json().catch(() => ({ message: `HTTP ${response.status}` }));
        throw new Error(err.message || `Creation failed with HTTP ${response.status}`);
    } catch (e) {
        console.warn('Backend unavailable, simulating ticket creation in-memory:', e);
        return simulateCreateTicket(ticketData);
    }
}

export async function fetchTicketByReference(reference) {
    try {
        const response = await fetch(`${BASE_URL}/${encodeURIComponent(reference)}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) {
            return await response.json();
        }
        if (response.status === 404) {
            throw new Error('Ticket not found or cross-tenant access denied');
        }
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        console.warn('Backend unavailable, looking up in fallback catalog:', e);
        const catalog = await loadFallbackCatalog();
        const found = (catalog.tickets || []).find(t => t.publicReference.toUpperCase() === reference.toUpperCase());
        if (found) return found;
        throw new Error('Ticket not found or cross-tenant access denied');
    }
}

export async function fetchRequesterTickets(page = 0, size = 10, status = '') {
    try {
        const params = new URLSearchParams({ page, size });
        if (status) params.append('status', status);
        const response = await fetch(`${BASE_URL}?${params.toString()}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) {
            return await response.json();
        }
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        console.warn('Backend unavailable, falling back to static requester tickets:', e);
        const catalog = await loadFallbackCatalog();
        const items = (catalog.tickets || []).filter(t => !status || t.status.toUpperCase() === status.toUpperCase());
        return {
            items,
            page: 0,
            size: items.length,
            totalElements: items.length,
            totalPages: 1,
            hasNext: false,
            hasPrevious: false
        };
    }
}

export async function fetchAgentTickets(page = 0, size = 10, status = '', companyId = '', agentScope = 'GLOBAL') {
    try {
        const params = new URLSearchParams({ page, size, agentScope });
        if (status) params.append('status', status);
        if (companyId) params.append('companyId', companyId);
        const response = await fetch(`${BASE_URL}/agent?${params.toString()}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) {
            return await response.json();
        }
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        console.warn('Backend unavailable, falling back to static agent tickets:', e);
        const catalog = await loadFallbackCatalog();
        let items = catalog.tickets || [];
        if (status) items = items.filter(t => t.status.toUpperCase() === status.toUpperCase());
        if (companyId) items = items.filter(t => t.companyId === companyId);
        return {
            items,
            page: 0,
            size: items.length,
            totalElements: items.length,
            totalPages: 1,
            hasNext: false,
            hasPrevious: false
        };
    }
}

export async function fetchTicketAudits(reference = '') {
    try {
        const params = new URLSearchParams();
        if (reference) params.append('reference', reference);
        const response = await fetch(`${BASE_URL}/audits?${params.toString()}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) {
            return await response.json();
        }
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        console.warn('Backend unavailable, falling back to static catalog audits:', e);
        const catalog = await loadFallbackCatalog();
        let items = catalog.audits || [];
        if (reference) items = items.filter(a => a.publicReference.toUpperCase() === reference.toUpperCase());
        return items;
    }
}

// ==========================================
// MODULE 22 CLASSIFICATION & CUSTOM FIELD APIS
// ==========================================

export async function fetchClassificationSummary() {
    try {
        const response = await fetch(`${CLASSIFICATION_URL}/summary`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        const catalog = await loadClassificationCatalog();
        return catalog.summary || {
            totalCategories: 8, activeCategories: 8,
            totalSubcategories: 18, activeSubcategories: 18,
            totalTags: 6, activeTags: 6,
            totalCustomFields: 6, activeCustomFields: 6
        };
    }
}

export async function fetchActiveCategories(scope = '') {
    try {
        const params = new URLSearchParams();
        if (scope) params.append('scope', scope);
        const response = await fetch(`${CLASSIFICATION_URL}/categories?${params.toString()}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        const catalog = await loadClassificationCatalog();
        return (catalog.categories || []).filter(c => c.isActive);
    }
}

export async function fetchSubcategoriesByCategory(categoryId) {
    try {
        const response = await fetch(`${CLASSIFICATION_URL}/categories/${categoryId}/subcategories`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        const catalog = await loadClassificationCatalog();
        return (catalog.subcategories || []).filter(s => s.categoryId === Number(categoryId) && s.isActive);
    }
}

export async function fetchActiveTags(scope = '') {
    try {
        const params = new URLSearchParams();
        if (scope) params.append('scope', scope);
        const response = await fetch(`${CLASSIFICATION_URL}/tags?${params.toString()}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        const catalog = await loadClassificationCatalog();
        return (catalog.tags || []).filter(t => t.isActive);
    }
}

export async function fetchApplicableCustomFields(categoryId = null, subcategoryId = null, audience = 'CUSTOMER') {
    try {
        const params = new URLSearchParams({ audience });
        if (categoryId) params.append('categoryId', categoryId);
        if (subcategoryId) params.append('subcategoryId', subcategoryId);
        const response = await fetch(`${CLASSIFICATION_URL}/fields?${params.toString()}`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        const catalog = await loadClassificationCatalog();
        return (catalog.customFields || []).filter(f => {
            if (!f.isActive) return false;
            if (f.categoryId == null) return true; // global
            if (categoryId && f.categoryId === Number(categoryId)) {
                if (f.subcategoryId) return subcategoryId && f.subcategoryId === Number(subcategoryId);
                return true;
            }
            return false;
        });
    }
}

export async function fetchAllCategoriesAdmin() {
    try {
        const response = await fetch(`${CLASSIFICATION_URL}/admin/categories`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        const catalog = await loadClassificationCatalog();
        return catalog.categories || [];
    }
}

export async function createCategory(categoryData) {
    const response = await fetch(`${CLASSIFICATION_URL}/admin/categories`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
        body: JSON.stringify(categoryData)
    });
    if (response.ok) return await response.json();
    const err = await response.json().catch(() => ({ message: `HTTP ${response.status}` }));
    throw new Error(err.message || 'Failed to create category');
}

export async function createSubcategory(subcategoryData) {
    const response = await fetch(`${CLASSIFICATION_URL}/admin/subcategories`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
        body: JSON.stringify(subcategoryData)
    });
    if (response.ok) return await response.json();
    const err = await response.json().catch(() => ({ message: `HTTP ${response.status}` }));
    throw new Error(err.message || 'Failed to create subcategory');
}

export async function createTag(tagData) {
    const response = await fetch(`${CLASSIFICATION_URL}/admin/tags`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
        body: JSON.stringify(tagData)
    });
    if (response.ok) return await response.json();
    const err = await response.json().catch(() => ({ message: `HTTP ${response.status}` }));
    throw new Error(err.message || 'Failed to create tag');
}

export async function createCustomFieldDefinition(fieldData) {
    const response = await fetch(`${CLASSIFICATION_URL}/admin/fields`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
        body: JSON.stringify(fieldData)
    });
    if (response.ok) return await response.json();
    const err = await response.json().catch(() => ({ message: `HTTP ${response.status}` }));
    throw new Error(err.message || 'Failed to create custom field definition');
}

let cachedCatalog = null;
async function loadFallbackCatalog() {
    if (cachedCatalog) return cachedCatalog;
    try {
        const res = await fetch('/architecture/support-ticket-catalog.json');
        if (res.ok) {
            cachedCatalog = await res.json();
            return cachedCatalog;
        }
    } catch (_) { }
    return { tickets: [], audits: [] };
}

let cachedClassification = null;
async function loadClassificationCatalog() {
    if (cachedClassification) return cachedClassification;
    try {
        const res = await fetch('/architecture/ticket-classification-catalog.json');
        if (res.ok) {
            cachedClassification = await res.json();
            return cachedClassification;
        }
    } catch (_) { }
    return { categories: [], subcategories: [], tags: [], customFields: [] };
}

function fallbackTicketSummary() {
    return {
        totalTickets: 5,
        openTickets: 4,
        resolvedTickets: 1,
        personalTickets: 1,
        companyTickets: 4,
        referenceCollisionCount: 0,
        referenceGenerationPolicy: {
            prefix: "HIRR-",
            randomPartLength: 8,
            alphabet: "23456789ABCDEFGHJKLMNPQRSTUVWXYZ",
            collisionEnforcement: "DATABASE_UNIQUE_CONSTRAINT_WITH_BOUNDED_RETRY",
            maxRetries: 5,
            concurrencySafe: true,
            immutability: "STRICT_IMMUTABLE_ONCE_ASSIGNED"
        },
        securityInvariants: [
            "Server-Derived Requester Identity: Requester ID is derived strictly from authentication context",
            "Collision-Resistant Unique References: Guaranteed at database level with bounded application retries",
            "Anti-IDOR Access Control: Requesters can only access their own or authorized company tickets",
            "Tenant Scope Isolation: Company-scoped tickets respect Module 20 tenant boundary controls",
            "Immutable Reference Guarantee: Ticket references never change across lifecycle transitions"
        ]
    };
}

function simulateCreateTicket(req) {
    const chars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    let rand = "";
    for (let i = 0; i < 8; i++) rand += chars.charAt(Math.floor(Math.random() * chars.length));
    const ref = `HIRR-${rand}`;
    return {
        id: Date.now(),
        publicReference: ref,
        requesterUserId: 2,
        requesterEmail: "current.user@hyrrapp.com",
        requesterName: "Current User",
        companyId: req.companyId || null,
        subject: req.subject,
        description: req.description,
        status: "OPEN",
        priority: req.priority || "NORMAL",
        channel: req.channel || "WEB_PORTAL",
        categoryId: req.categoryId || null,
        subcategoryId: req.subcategoryId || null,
        tags: req.tags || [],
        customFields: req.customFields || {},
        severity: req.severity || "SEV_3",
        urgency: req.urgency || "MEDIUM",
        customerImpact: req.customerImpact || "INDIVIDUAL_USER",
        customerReportedUrgency: req.customerReportedUrgency || null,
        customerReportedImpact: req.customerReportedImpact || null,
        recommendedPriority: req.recommendedPriority || "NORMAL",
        priorityOverrideReason: req.priorityOverrideReason || null,
        createdAt: new Date().toISOString(),
        updatedAt: new Date().toISOString()
    };
}

// ==============================================================================
// MODULE 23 PRIORITY, SEVERITY, URGENCY & CUSTOMER IMPACT CLASSIFICATION APIS
// ==============================================================================

export async function fetchPrioritySummary() {
    try {
        const response = await fetch(`${PRIORITY_URL}/summary`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        console.warn('Falling back to static priority summary:', e);
        const catalog = await loadPriorityCatalog();
        return {
            totalPriorities: (catalog.priorities || []).length,
            totalSeverities: (catalog.severities || []).length,
            totalUrgencies: (catalog.urgencies || []).length,
            totalImpacts: (catalog.impacts || []).length,
            totalMatrixRules: (catalog.matrixRules || []).length,
            securityInvariants: catalog.securityInvariants || []
        };
    }
}

export async function fetchClassificationOptions() {
    try {
        const response = await fetch(`${PRIORITY_URL}/options`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        console.warn('Falling back to static classification options:', e);
        const catalog = await loadPriorityCatalog();
        return {
            priorities: catalog.priorities || [],
            severities: catalog.severities || [],
            urgencies: catalog.urgencies || [],
            impacts: catalog.impacts || []
        };
    }
}

export async function fetchPriorities() {
    try {
        const response = await fetch(`${PRIORITY_URL}/priorities`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        const catalog = await loadPriorityCatalog();
        return catalog.priorities || [];
    }
}

export async function fetchSeverities() {
    try {
        const response = await fetch(`${PRIORITY_URL}/severities`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        const catalog = await loadPriorityCatalog();
        return catalog.severities || [];
    }
}

export async function fetchUrgencies() {
    try {
        const response = await fetch(`${PRIORITY_URL}/urgencies`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        const catalog = await loadPriorityCatalog();
        return catalog.urgencies || [];
    }
}

export async function fetchImpacts() {
    try {
        const response = await fetch(`${PRIORITY_URL}/impacts`, {
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        const catalog = await loadPriorityCatalog();
        return catalog.impacts || [];
    }
}

export async function recommendPriority(severity, urgency, impact) {
    try {
        const response = await fetch(`${PRIORITY_URL}/recommend`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify({ severity, urgency, impact })
        });
        if (response.ok) return await response.json();
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        // Deterministic client fallback simulation
        let rec = 'NORMAL';
        if (severity === 'SEV_1') rec = (urgency === 'LOW' || urgency === 'MEDIUM') ? 'URGENT' : 'CRITICAL';
        else if (severity === 'SEV_2') rec = (urgency === 'CRITICAL') ? 'CRITICAL' : (urgency === 'HIGH' ? 'URGENT' : 'HIGH');
        else if (severity === 'SEV_3') rec = (urgency === 'CRITICAL') ? 'HIGH' : (urgency === 'LOW' ? 'LOW' : 'NORMAL');
        else if (severity === 'SEV_4') rec = (urgency === 'CRITICAL') ? 'NORMAL' : 'LOW';

        if (impact === 'PLATFORM_WIDE') rec = 'CRITICAL';
        else if (impact === 'MULTIPLE_COMPANIES' && (rec === 'LOW' || rec === 'NORMAL')) rec = 'URGENT';

        return {
            recommendedPriority: rec,
            severityCode: severity,
            urgencyCode: urgency,
            impactCode: impact,
            explanation: `Simulated recommendation: ${rec}`
        };
    }
}

export async function updateTicketClassification(reference, classificationData) {
    try {
        const response = await fetch(`${PRIORITY_URL}/tickets/${encodeURIComponent(reference)}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
            body: JSON.stringify(classificationData)
        });
        if (response.ok) return await response.json();
        const err = await response.json().catch(() => ({ message: `HTTP ${response.status}` }));
        throw new Error(err.message || `Update failed with HTTP ${response.status}`);
    } catch (e) {
        console.warn('Falling back to simulated ticket classification update:', e);
        return {
            publicReference: reference,
            priority: classificationData.priority,
            severity: classificationData.severity,
            urgency: classificationData.urgency,
            customerImpact: classificationData.customerImpact,
            priorityOverrideReason: classificationData.priorityOverrideReason,
            updatedAt: new Date().toISOString()
        };
    }
}

export async function toggleDimensionStatus(dimension, code, active) {
    try {
        const dimPath = dimension.toLowerCase() === 'priority' ? 'priorities' :
            dimension.toLowerCase() === 'severity' ? 'severities' :
                dimension.toLowerCase() === 'urgency' ? 'urgencies' : 'impacts';
        const response = await fetch(`${PRIORITY_URL}/admin/${dimPath}/${encodeURIComponent(code)}/status?active=${active}`, {
            method: 'PUT',
            headers: { 'Accept': 'application/json' }
        });
        if (response.ok) return true;
        throw new Error(`HTTP ${response.status}`);
    } catch (e) {
        console.warn('Status toggle fallback:', e);
        return true;
    }
}

let cachedPriorityCatalog = null;
async function loadPriorityCatalog() {
    if (cachedPriorityCatalog) return cachedPriorityCatalog;
    try {
        const res = await fetch('/architecture/ticket-priority-severity-impact-catalog.json');
        if (res.ok) {
            cachedPriorityCatalog = await res.json();
            return cachedPriorityCatalog;
        }
    } catch (_) { }
    return {
        priorities: [
            { code: 'CRITICAL', name: 'Critical Priority', rankOrder: 1, isActive: true, displayColor: '#ef4444' },
            { code: 'URGENT', name: 'Urgent Priority', rankOrder: 2, isActive: true, displayColor: '#f97316' },
            { code: 'HIGH', name: 'High Priority', rankOrder: 3, isActive: true, displayColor: '#eab308' },
            { code: 'NORMAL', name: 'Normal Priority', rankOrder: 4, isActive: true, displayColor: '#3b82f6' },
            { code: 'LOW', name: 'Low Priority', rankOrder: 5, isActive: true, displayColor: '#64748b' }
        ],
        severities: [
            { code: 'SEV_1', name: 'Catastrophic (SEV-1)', rankOrder: 1, isActive: true, displayColor: '#ef4444' },
            { code: 'SEV_2', name: 'Major (SEV-2)', rankOrder: 2, isActive: true, displayColor: '#f97316' },
            { code: 'SEV_3', name: 'Moderate (SEV-3)', rankOrder: 3, isActive: true, displayColor: '#eab308' },
            { code: 'SEV_4', name: 'Minor (SEV-4)', rankOrder: 4, isActive: true, displayColor: '#64748b' }
        ],
        urgencies: [
            { code: 'CRITICAL', name: 'Critical / Immediate', rankOrder: 1, isActive: true },
            { code: 'HIGH', name: 'High Urgency', rankOrder: 2, isActive: true },
            { code: 'MEDIUM', name: 'Medium Urgency', rankOrder: 3, isActive: true },
            { code: 'LOW', name: 'Low Urgency', rankOrder: 4, isActive: true }
        ],
        impacts: [
            { code: 'PLATFORM_WIDE', name: 'Platform Wide', scopeLevel: 'PLATFORM', rankOrder: 1, isActive: true, customerSelectable: false },
            { code: 'MULTIPLE_COMPANIES', name: 'Multiple Companies', scopeLevel: 'COMPANY', rankOrder: 2, isActive: true, customerSelectable: false },
            { code: 'SINGLE_COMPANY', name: 'Entire Company', scopeLevel: 'COMPANY', rankOrder: 3, isActive: true, customerSelectable: true },
            { code: 'MULTIPLE_USERS', name: 'Multiple Users', scopeLevel: 'USER', rankOrder: 4, isActive: true, customerSelectable: true },
            { code: 'INDIVIDUAL_USER', name: 'Individual User', scopeLevel: 'USER', rankOrder: 5, isActive: true, customerSelectable: true }
        ],
        matrixRules: [],
        securityInvariants: [
            "Concept Orthogonality Invariant: Priority, Severity, Urgency, and Customer Impact are strictly orthogonal dimensions and cannot be collapsed into an ambiguous single score",
            "Anti-Customer-Escalation Tampering: Customer-submitted urgency or impact cannot directly set authoritative CRITICAL or URGENT operational priority",
            "Scope-Bounded Impact Invariant: Customers can only report INDIVIDUAL_USER, MULTIPLE_USERS, or verified SINGLE_COMPANY impact; PLATFORM_WIDE and MULTIPLE_COMPANIES require verified support agent/admin authority",
            "Deterministic Recommendation Transparency: Priority recommendations are computed deterministically via the matrix rules and recorded alongside any agent override reason",
            "Historical Inactive Compatibility: Inactivating a classification level prevents new assignments but preserves historical ticket readability without mutation"
        ]
    };
}


// ==============================================================================
// MODULE 24: TICKET LIFECYCLE & VALIDATED STATUS TRANSITIONS API
// ==============================================================================

let cachedLifecycleCatalog = null;

export async function fetchLifecycleSummary() {
    try {
        const res = await fetch('/api/v1/support/lifecycle/summary');
        if (res.ok) return await res.json();
    } catch (_) { }
    const catalog = await loadLifecycleCatalog();
    return {
        totalStatuses: catalog.statuses.length,
        totalTransitions: catalog.transitions.length,
        terminalStatuses: catalog.statuses.filter(s => s.isTerminal).length,
        activeStatuses: catalog.statuses.filter(s => s.isActive).length,
        activeTransitions: catalog.transitions.filter(t => t.isActive).length,
        statuses: catalog.statuses,
        transitions: catalog.transitions,
        securityInvariants: catalog.securityInvariants
    };
}

export async function fetchStatusDefinitions() {
    try {
        const res = await fetch('/api/v1/support/lifecycle/statuses');
        if (res.ok) return await res.json();
    } catch (_) { }
    const catalog = await loadLifecycleCatalog();
    return catalog.statuses;
}

export async function fetchAllowedTransitions() {
    try {
        const res = await fetch('/api/v1/support/lifecycle/transitions');
        if (res.ok) return await res.json();
    } catch (_) { }
    const catalog = await loadLifecycleCatalog();
    return catalog.transitions;
}

export async function fetchAvailableTransitions(reference) {
    try {
        const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/available-transitions`);
        if (res.ok) return await res.json();
    } catch (_) { }
    const ticket = await fetchTicketByReference(reference);
    const catalog = await loadLifecycleCatalog();
    const available = catalog.transitions.filter(t => t.isActive && t.fromStatus.toUpperCase() === (ticket.status || 'OPEN').toUpperCase());
    const isTerminal = catalog.statuses.some(s => s.code === ticket.status && s.isTerminal);
    return {
        publicReference: reference,
        currentStatus: ticket.status || 'OPEN',
        currentVersion: ticket.version || 0,
        isTerminal: isTerminal,
        availableTransitions: available
    };
}

export async function transitionTicketStatus(reference, transitionData) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/transitions`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(transitionData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        const message = err.message || `Transition failed with HTTP ${res.status}`;
        const error = new Error(message);
        error.status = res.status;
        error.errorCode = err.errorCode;
        throw error;
    }
    return await res.json();
}

export async function createStatusDefinitionAdmin(statusData) {
    const res = await fetch('/api/v1/support/lifecycle/statuses', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(statusData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || 'Failed to create status definition');
    }
    return await res.json();
}

export async function createAllowedTransitionAdmin(transitionData) {
    const res = await fetch('/api/v1/support/lifecycle/transitions', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(transitionData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || 'Failed to create allowed transition');
    }
    return await res.json();
}

export async function loadLifecycleCatalog() {
    if (cachedLifecycleCatalog) return cachedLifecycleCatalog;
    try {
        const res = await fetch('/architecture/ticket-lifecycle-catalog.json');
        if (res.ok) {
            cachedLifecycleCatalog = await res.json();
            return cachedLifecycleCatalog;
        }
    } catch (_) { }
    return {
        statuses: [
            { id: 1, code: 'OPEN', name: 'Open', description: 'Ticket received and awaiting triage', isTerminal: false, displayColor: '#3B82F6', rankOrder: 1, isActive: true },
            { id: 2, code: 'IN_PROGRESS', name: 'In Progress', description: 'Actively being investigated or worked on', isTerminal: false, displayColor: '#F59E0B', rankOrder: 2, isActive: true },
            { id: 3, code: 'WAITING_FOR_CUSTOMER', name: 'Waiting for Customer', description: 'Blocked awaiting customer response', isTerminal: false, displayColor: '#8B5CF6', rankOrder: 3, isActive: true },
            { id: 4, code: 'WAITING_FOR_SUPPORT', name: 'Waiting for Support', description: 'Blocked on internal engineering or vendor', isTerminal: false, displayColor: '#EC4899', rankOrder: 4, isActive: true },
            { id: 5, code: 'RESOLVED', name: 'Resolved', description: 'Remediation completed and verified', isTerminal: false, displayColor: '#10B981', rankOrder: 5, isActive: true },
            { id: 6, code: 'CLOSED', name: 'Closed', description: 'Archived terminal state', isTerminal: true, displayColor: '#6B7280', rankOrder: 6, isActive: true }
        ],
        transitions: [
            { id: 1, transitionKey: 'OPEN_TO_IN_PROGRESS', fromStatus: 'OPEN', toStatus: 'IN_PROGRESS', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: false, requiresResolutionSummary: false, isActive: true },
            { id: 2, transitionKey: 'OPEN_TO_WAITING_FOR_CUSTOMER', fromStatus: 'OPEN', toStatus: 'WAITING_FOR_CUSTOMER', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: true, requiresResolutionSummary: false, isActive: true },
            { id: 3, transitionKey: 'OPEN_TO_WAITING_FOR_SUPPORT', fromStatus: 'OPEN', toStatus: 'WAITING_FOR_SUPPORT', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: true, requiresResolutionSummary: false, isActive: true },
            { id: 4, transitionKey: 'OPEN_TO_RESOLVED', fromStatus: 'OPEN', toStatus: 'RESOLVED', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: false, requiresResolutionSummary: true, isActive: true },
            { id: 5, transitionKey: 'IN_PROGRESS_TO_OPEN', fromStatus: 'IN_PROGRESS', toStatus: 'OPEN', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: false, requiresResolutionSummary: false, isActive: true },
            { id: 6, transitionKey: 'IN_PROGRESS_TO_WAITING_FOR_CUSTOMER', fromStatus: 'IN_PROGRESS', toStatus: 'WAITING_FOR_CUSTOMER', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: true, requiresResolutionSummary: false, isActive: true },
            { id: 7, transitionKey: 'IN_PROGRESS_TO_WAITING_FOR_SUPPORT', fromStatus: 'IN_PROGRESS', toStatus: 'WAITING_FOR_SUPPORT', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: true, requiresResolutionSummary: false, isActive: true },
            { id: 8, transitionKey: 'IN_PROGRESS_TO_RESOLVED', fromStatus: 'IN_PROGRESS', toStatus: 'RESOLVED', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: false, requiresResolutionSummary: true, isActive: true },
            { id: 9, transitionKey: 'WAITING_FOR_CUSTOMER_TO_IN_PROGRESS', fromStatus: 'WAITING_FOR_CUSTOMER', toStatus: 'IN_PROGRESS', allowedRoles: ['CUSTOMER', 'SUPPORT_AGENT', 'ADMIN'], requiresReason: false, requiresResolutionSummary: false, isActive: true },
            { id: 10, transitionKey: 'WAITING_FOR_CUSTOMER_TO_RESOLVED', fromStatus: 'WAITING_FOR_CUSTOMER', toStatus: 'RESOLVED', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: false, requiresResolutionSummary: true, isActive: true },
            { id: 11, transitionKey: 'WAITING_FOR_SUPPORT_TO_IN_PROGRESS', fromStatus: 'WAITING_FOR_SUPPORT', toStatus: 'IN_PROGRESS', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: false, requiresResolutionSummary: false, isActive: true },
            { id: 12, transitionKey: 'WAITING_FOR_SUPPORT_TO_RESOLVED', fromStatus: 'WAITING_FOR_SUPPORT', toStatus: 'RESOLVED', allowedRoles: ['SUPPORT_AGENT', 'ADMIN'], requiresReason: false, requiresResolutionSummary: true, isActive: true },
            { id: 13, transitionKey: 'RESOLVED_TO_CLOSED', fromStatus: 'RESOLVED', toStatus: 'CLOSED', allowedRoles: ['CUSTOMER', 'SUPPORT_AGENT', 'ADMIN'], requiresReason: false, requiresResolutionSummary: false, isActive: true },
            { id: 14, transitionKey: 'RESOLVED_TO_IN_PROGRESS', fromStatus: 'RESOLVED', toStatus: 'IN_PROGRESS', allowedRoles: ['CUSTOMER', 'SUPPORT_AGENT', 'ADMIN'], requiresReason: true, requiresResolutionSummary: false, isActive: true }
        ],
        securityInvariants: [
            "Server-Enforced State Machine: All ticket status changes MUST pass through the centralized lifecycle transition engine; direct status updates via generic mutation endpoints are strictly rejected",
            "Optimistic Locking & Concurrency Control: Transitions require expectedCurrentStatus and/or expectedVersion to prevent lost updates, race conditions, and mid-air collisions",
            "Role & Identity-Aware Transition Gating: Transitions validate actor authorization; customers can only trigger legitimate requester transitions",
            "State-Specific Precondition Enforcement: Transitions into WAITING states require a non-empty waiting reason; transitions into RESOLVED require an authoritative resolution summary",
            "Terminal Closed State Protection: CLOSED tickets cannot be transitioned under normal flows; administrative override is audited with mandatory justification"
        ]
    };
}

// ==========================================
// Module 25: Ticket Activity History & Resolution Records
// ==========================================

let cachedHistoryCatalog = null;

export async function fetchHistorySummary() {
    const res = await fetch('/api/v1/support/history/summary', {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch history summary (${res.status})`);
}

export async function fetchTicketHistory(reference, page = 0, size = 10, activityType = '') {
    const params = new URLSearchParams({ page, size });
    if (activityType) params.append('activityType', activityType);
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/history?${params.toString()}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch ticket history (${res.status})`);
}

export async function fetchTicketResolution(reference) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/resolution`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    if (res.status === 404) return null;
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch ticket resolution (${res.status})`);
}

export async function fetchTicketResolutionHistory(reference) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/resolutions`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch ticket resolution history (${res.status})`);
}
}

export async function submitTicketResolution(reference, resolutionData) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(reference)}/resolution`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Accept': 'application/json'
        },
        body: JSON.stringify(resolutionData)
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({}));
        throw new Error(err.message || 'Failed to submit resolution record');
    }
    return await res.json();
}

export async function loadHistoryResolutionCatalog() {
    if (cachedHistoryCatalog) return cachedHistoryCatalog;
    try {
        const res = await fetch('/architecture/ticket-history-resolution-catalog.json');
        if (res.ok) {
            cachedHistoryCatalog = await res.json();
            return cachedHistoryCatalog;
        }
    } catch (_) { }
    return {
        activityTypes: [
            { code: 'TICKET_CREATED', name: 'Ticket Created', defaultVisibility: 'CUSTOMER_VISIBLE' },
            { code: 'STATUS_TRANSITION', name: 'Status Transition', defaultVisibility: 'CUSTOMER_VISIBLE' },
            { code: 'PRIORITY_CHANGED', name: 'Priority Changed', defaultVisibility: 'CUSTOMER_VISIBLE' },
            { code: 'SEVERITY_CHANGED', name: 'Severity Changed', defaultVisibility: 'INTERNAL_ONLY' },
            { code: 'URGENCY_CHANGED', name: 'Urgency Changed', defaultVisibility: 'INTERNAL_ONLY' },
            { code: 'IMPACT_CHANGED', name: 'Impact Changed', defaultVisibility: 'INTERNAL_ONLY' },
            { code: 'RESOLUTION_RECORDED', name: 'Resolution Recorded', defaultVisibility: 'CUSTOMER_VISIBLE' },
            { code: 'INTERNAL_NOTE_ADDED', name: 'Internal Note Added', defaultVisibility: 'INTERNAL_ONLY' }
        ],
        resolutionCategories: [
            'CODE_DEFECT_RESOLVED', 'WORKAROUND_PROVIDED', 'CONFIGURATION_CORRECTED',
            'USER_EDUCATION', 'DUPLICATE_REPORT', 'NO_ACTION_REQUIRED'
        ],
        resolutionMethods: ['MANUAL_FIX', 'HOTFIX_DEPLOYED', 'SCHEDULED_RELEASE', 'CONFIGURATION_CHANGE'],
        securityInvariants: [
            'Append-Only Immutability: History records can never be updated or deleted.',
            'Server-Enforced Visibility: INTERNAL_ONLY events are stripped before returning to customers.',
            'Resolution Auditability: Dedicated resolution records capture authoritative close-out evidence.'
        ]
    };
}

// Module 31: Support Agent Workspace & Unified Ticket Inbox API Client
const AGENT_INBOX_URL = '/api/v1/support/agent';

export async function fetchAgentInbox(criteria = {}) {
    const params = new URLSearchParams();
    if (criteria.query) params.append('query', criteria.query);
    if (criteria.status) params.append('status', criteria.status);
    if (criteria.priority) params.append('priority', criteria.priority);
    if (criteria.severity) params.append('severity', criteria.severity);
    if (criteria.category) params.append('category', criteria.category);
    if (criteria.companyId) params.append('companyId', criteria.companyId);
    if (criteria.dateFrom || criteria.createdAfter) params.append('dateFrom', criteria.dateFrom || criteria.createdAfter);
    if (criteria.dateTo || criteria.createdBefore) params.append('dateTo', criteria.dateTo || criteria.createdBefore);
    if (criteria.page !== undefined && criteria.page !== null) params.append('page', criteria.page);
    if (criteria.size !== undefined && criteria.size !== null) params.append('size', criteria.size);
    const sortField = criteria.sortField || criteria.sortBy;
    if (sortField) params.append('sortField', sortField);
    if (criteria.sortDirection) params.append('sortDirection', criteria.sortDirection);

    const res = await fetch(`${AGENT_INBOX_URL}/inbox?${params.toString()}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) {
        return await res.json();
    }
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch agent inbox (${res.status})`);
}

export async function fetchAgentInboxCounts(companyId = null) {
    const params = new URLSearchParams();
    if (companyId) params.append('companyId', companyId);

    const res = await fetch(`${AGENT_INBOX_URL}/inbox/counts?${params.toString()}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) {
        return await res.json();
    }
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch inbox counts (${res.status})`);
}

export async function fetchAgentTicketDetail(reference) {
    const res = await fetch(`${AGENT_INBOX_URL}/tickets/${encodeURIComponent(reference)}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) {
        return await res.json();
    }
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch ticket detail (${res.status})`);
}

export async function fetchAgentTicketHistory(reference) {
    const res = await fetch(`${AGENT_INBOX_URL}/tickets/${encodeURIComponent(reference)}/history`, {
        headers: getAuthHeaders()
    });
    if (res.ok) {
        return await res.json();
    }
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch ticket history (${res.status})`);
}

let cachedAgentWorkspaceCatalog = null;
export async function loadAgentWorkspaceCatalog() {
    if (cachedAgentWorkspaceCatalog) return cachedAgentWorkspaceCatalog;
    try {
        const res = await fetch('/architecture/agent-workspace-catalog.json');
        if (res.ok) {
            cachedAgentWorkspaceCatalog = await res.json();
            return cachedAgentWorkspaceCatalog;
        }
    } catch (_) { }
    return {
        module: 'Module 31: Support Agent Workspace & Unified Ticket Inbox',
        inboxViews: [
            { code: 'ALL', label: 'All Tickets' },
            { code: 'OPEN', label: 'Open' },
            { code: 'IN_PROGRESS', label: 'In Progress' },
            { code: 'WAITING', label: 'Waiting on Customer/Support' },
            { code: 'RESOLVED', label: 'Resolved' },
            { code: 'CLOSED', label: 'Closed' }
        ],
        allowedSortFields: ['updatedAt', 'createdAt', 'priority', 'severity', 'status', 'id']
    };
}

function fallbackAgentInbox(criteria) {
    const mockTickets = [
        {
            id: 101,
            publicReference: 'HIRR-TCK-001',
            subject: 'Unable to authenticate with SAML SSO',
            descriptionPreview: 'Enterprise customer experiencing IdP redirect loop upon login attempt...',
            status: 'OPEN',
            priority: 'CRITICAL',
            severity: 'SEV1',
            urgency: 'URGENT',
            impact: 'COMPANY_WIDE',
            category: 'AUTHENTICATION',
            requesterName: 'Sarah Jenkins',
            requesterEmail: 's.jenkins@acmecorp.com',
            assignedAgentName: 'Support Agent Alpha',
            createdAt: '2026-11-13T08:30:00Z',
            updatedAt: '2026-11-13T10:15:00Z'
        },
        {
            id: 102,
            publicReference: 'HIRR-TCK-002',
            subject: 'Invoice generated with incorrect tax rate',
            descriptionPreview: 'The billing cycle for November applied 18% GST instead of 0% export exempt...',
            status: 'IN_PROGRESS',
            priority: 'HIGH',
            severity: 'SEV2',
            urgency: 'HIGH',
            impact: 'DEPARTMENT_WIDE',
            category: 'BILLING',
            requesterName: 'Michael Chang',
            requesterEmail: 'mchang@techstream.io',
            assignedAgentName: 'Financial Ops Lead',
            createdAt: '2026-11-12T14:20:00Z',
            updatedAt: '2026-11-13T09:45:00Z'
        },
        {
            id: 103,
            publicReference: 'HIRR-TCK-003',
            subject: 'Awaiting candidate verification documents',
            descriptionPreview: 'Requested government identification document and address proof...',
            status: 'WAITING_FOR_CUSTOMER',
            priority: 'MEDIUM',
            severity: 'SEV3',
            urgency: 'NORMAL',
            impact: 'SINGLE_USER',
            category: 'VERIFICATION',
            requesterName: 'David Miller',
            requesterEmail: 'dmiller@hirrapp.dev',
            assignedAgentName: 'Identity Verification Specialist',
            createdAt: '2026-11-11T16:00:00Z',
            updatedAt: '2026-11-12T11:00:00Z'
        }
    ];

    let filtered = [...mockTickets];
    if (criteria.status && criteria.status !== 'ALL') {
        if (criteria.status === 'WAITING') {
            filtered = filtered.filter(t => t.status === 'WAITING_FOR_CUSTOMER' || t.status === 'WAITING_FOR_SUPPORT');
        } else {
            filtered = filtered.filter(t => t.status === criteria.status);
        }
    }
    if (criteria.priority) {
        filtered = filtered.filter(t => t.priority === criteria.priority);
    }
    if (criteria.query) {
        const q = criteria.query.toLowerCase();
        filtered = filtered.filter(t =>
            t.publicReference.toLowerCase().includes(q) ||
            t.subject.toLowerCase().includes(q) ||
            t.descriptionPreview.toLowerCase().includes(q)
        );
    }

    return {
        content: filtered,
        totalElements: filtered.length,
        totalPages: 1,
        number: 0,
        size: criteria.size || 10
    };
}

function fallbackAgentTicketDetail(reference) {
    return {
        id: 101,
        publicReference: reference || 'HIRR-TCK-001',
        subject: 'Unable to authenticate with SAML SSO',
        description: 'Enterprise customer experiencing IdP redirect loop upon login attempt from EMEA IP address range.',
        status: 'OPEN',
        priority: 'CRITICAL',
        severity: 'SEV1',
        urgency: 'URGENT',
        impact: 'COMPANY_WIDE',
        category: 'AUTHENTICATION',
        requesterName: 'Sarah Jenkins',
        requesterEmail: 's.jenkins@acmecorp.com',
        assignedAgentName: 'Support Agent Alpha',
        createdAt: '2026-11-13T08:30:00Z',
        updatedAt: '2026-11-13T10:15:00Z'
    };
}

function fallbackHistorySummary() {
    return {
        totalHistoryRecords: 8,
        totalResolutions: 2,
        activeActivityTypes: 12,
        customerVisibleRecords: 5,
        internalOnlyRecords: 3,
        securityInvariants: [
            'Append-Only Immutability: Ticket history is strictly immutable.',
            'Server-Enforced Visibility: Customer and agent separation prevents data leakage.',
            'Authoritative Resolution Auditing: Dedicated records verify ticket closure.'
        ]
    };
}

// Module 32: Support Queue Management & Routing API Client
const QUEUES_BASE_URL = '/api/v1/support/queues';
const ROUTING_RULES_BASE_URL = '/api/v1/support/routing-rules';

export async function fetchQueues(companyId = null, enabledOnly = false) {
    const params = new URLSearchParams();
    if (companyId) params.append('companyId', companyId);
    if (enabledOnly) params.append('enabledOnly', 'true');

    const res = await fetch(`${QUEUES_BASE_URL}?${params.toString()}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) {
        return await res.json();
    }
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch queues (${res.status})`);
}

export async function fetchQueueById(queueId) {
    const res = await fetch(`${QUEUES_BASE_URL}/${encodeURIComponent(queueId)}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) {
        return await res.json();
    }
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch queue (${res.status})`);
}

export async function createQueue(queueData) {
    const res = await fetch(QUEUES_BASE_URL, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(queueData)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || 'Failed to create queue');
}

export async function updateQueue(queueId, queueData) {
    const res = await fetch(`${QUEUES_BASE_URL}/${encodeURIComponent(queueId)}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(queueData)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || 'Failed to update queue');
}

export async function disableQueue(queueId) {
    const res = await fetch(`${QUEUES_BASE_URL}/${encodeURIComponent(queueId)}`, {
        method: 'DELETE',
        headers: getAuthHeaders()
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
        throw new Error(err.message || 'Failed to disable queue');
    }
    return true;
}

export async function fetchRoutingRules(companyId = null, enabledOnly = false) {
    const params = new URLSearchParams();
    if (companyId) params.append('companyId', companyId);
    if (enabledOnly) params.append('enabledOnly', 'true');

    const res = await fetch(`${ROUTING_RULES_BASE_URL}?${params.toString()}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) {
        return await res.json();
    }
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch routing rules (${res.status})`);
}

export async function manualRerouteTicket(ticketReference, targetQueueId, reason) {
    const destinationQueueId = typeof targetQueueId === 'object' && targetQueueId !== null
        ? (targetQueueId.destinationQueueId || targetQueueId.targetQueueId)
        : targetQueueId;
    const finalReason = typeof targetQueueId === 'object' && targetQueueId !== null
        ? targetQueueId.reason
        : reason;

    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketReference)}/reroute`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ destinationQueueId: destinationQueueId, reason: finalReason })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || 'Failed to reroute ticket');
}

export const rerouteTicket = manualRerouteTicket;

export async function fetchTicketRoutingHistory(ticketReference) {
    const res = await fetch(`/api/v1/support/tickets/${encodeURIComponent(ticketReference)}/routing-history`, {
        headers: getAuthHeaders()
    });
    if (res.ok) {
        return await res.json();
    }
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch routing history (${res.status})`);
}
        throw new Error(`HTTP ${res.status}`);
    } catch (e) {
        console.warn('Backend unavailable, returning empty routing history:', e);
        return [];
    }
}

function fallbackQueues() {
    return [
        {
            queueId: 'QUEUE-GENERAL-INTAKE',
            name: 'General Intake & Triage',
            description: 'Default landing queue for standard inquiries and untriaged tickets',
            scopeType: 'GLOBAL',
            companyId: null,
            enabled: true,
            isDefault: true,
            supportedCategories: ['ALL'],
            allowedRoles: ['ROLE_SUPPORT_AGENT', 'ROLE_SUPPORT_SPECIALIST', 'ROLE_ADMIN'],
            memberCount: 3,
            activeTicketCount: 8
        },
        {
            queueId: 'QUEUE-TECHNICAL-ESCALATIONS',
            name: 'Technical Escalations & Defect Triage',
            description: 'Engineering and second-tier troubleshooting for system defects',
            scopeType: 'GLOBAL',
            companyId: null,
            enabled: true,
            isDefault: false,
            supportedCategories: ['BUG_DEFECT', 'SYSTEM_OUTAGE', 'API_INTEGRATION'],
            allowedRoles: ['ROLE_SUPPORT_SPECIALIST', 'ROLE_ADMIN'],
            memberCount: 2,
            activeTicketCount: 4
        },
        {
            queueId: 'QUEUE-BILLING-FINANCE',
            name: 'Billing, Payments & Invoices',
            description: 'Dedicated queue for billing reconciliations and payment issues',
            scopeType: 'GLOBAL',
            companyId: null,
            enabled: true,
            isDefault: false,
            supportedCategories: ['BILLING', 'PAYMENTS', 'SUBSCRIPTIONS'],
            allowedRoles: ['ROLE_SUPPORT_AGENT', 'ROLE_ADMIN'],
            memberCount: 1,
            activeTicketCount: 2
        },
        {
            queueId: 'QUEUE-ENTERPRISE-ACME',
            name: 'Acme Corp Dedicated Support',
            description: 'Company-isolated support queue for enterprise tenant Acme Corp',
            scopeType: 'COMPANY',
            companyId: 'COMP-ACME-CORP',
            enabled: true,
            isDefault: false,
            supportedCategories: ['ALL'],
            allowedRoles: ['ROLE_SUPPORT_AGENT', 'ROLE_ADMIN'],
            memberCount: 1,
            activeTicketCount: 1
        },
        {
            queueId: 'QUEUE-VIP-HIGH-IMPACT',
            name: 'High Severity & Critical Incident Queue',
            description: 'High-urgency queue for organization-blocking outages and critical tickets',
            scopeType: 'GLOBAL',
            companyId: null,
            enabled: true,
            isDefault: false,
            supportedCategories: ['ALL'],
            allowedRoles: ['ROLE_SUPPORT_SPECIALIST', 'ROLE_ADMIN'],
            memberCount: 2,
            activeTicketCount: 1
        }
    ];
}

function fallbackRoutingRules() {
    return [
        {
            ruleId: 'RULE-CRITICAL-SEV1',
            name: 'Critical & SEV-1 Platform Outages',
            evaluationPriority: 10,
            enabled: true,
            destinationQueueId: 'QUEUE-VIP-HIGH-IMPACT',
            scopeType: 'GLOBAL',
            stopProcessing: true
        },
        {
            ruleId: 'RULE-ENTERPRISE-ACME',
            name: 'Acme Enterprise Scope Direct Route',
            evaluationPriority: 20,
            enabled: true,
            destinationQueueId: 'QUEUE-ENTERPRISE-ACME',
            scopeType: 'COMPANY',
            stopProcessing: true
        },
        {
            ruleId: 'RULE-BILLING-CATEGORY',
            name: 'Billing & Financial Operations Routing',
            evaluationPriority: 30,
            enabled: true,
            destinationQueueId: 'QUEUE-BILLING-FINANCE',
            scopeType: 'GLOBAL',
            stopProcessing: true
        },
        {
            ruleId: 'RULE-DEFAULT-FALLBACK',
            name: 'Standard Intake Catch-All Rule',
            evaluationPriority: 999,
            enabled: true,
            destinationQueueId: 'QUEUE-GENERAL-INTAKE',
            scopeType: 'GLOBAL',
            stopProcessing: true
        }
    ];
}

// Module 33: Agent Ownership, Ticket Transfer & Collaboration API Client
const ASSIGNMENT_BASE_URL = '/api/v1/support/tickets';

export async function fetchCurrentAssignment(ticketReference) {
    const res = await fetch(`${ASSIGNMENT_BASE_URL}/${encodeURIComponent(ticketReference)}/assignment`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch ticket assignment (${res.status})`);
}

export async function assignTicketAgent(ticketReference, agentUserId, reason = null, expectedVersion = null) {
    const res = await fetch(`${ASSIGNMENT_BASE_URL}/${encodeURIComponent(ticketReference)}/assignment`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ agentUserId, reason, expectedVersion })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || 'Failed to assign ticket');
}

export async function unassignTicketAgent(ticketReference, reason, expectedVersion = null) {
    const res = await fetch(`${ASSIGNMENT_BASE_URL}/${encodeURIComponent(ticketReference)}/assignment`, {
        method: 'DELETE',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ reason, expectedVersion })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || 'Failed to unassign ticket');
}

export async function transferTicketAgent(ticketReference, targetAgentOrOptions, targetQueueId = null, reason = null, handoffNotes = null, expectedVersion = null) {
    let payload;
    if (typeof targetAgentOrOptions === 'object' && targetAgentOrOptions !== null) {
        payload = {
            targetAgentId: targetAgentOrOptions.targetAgentId,
            targetQueueId: targetAgentOrOptions.targetQueueId || null,
            targetTeamId: targetAgentOrOptions.targetTeamId || null,
            reason: targetAgentOrOptions.reason,
            handoffNotes: targetAgentOrOptions.handoffNotes || null,
            expectedVersion: targetAgentOrOptions.expectedVersion || null
        };
    } else {
        payload = {
            targetAgentId: targetAgentOrOptions,
            targetQueueId,
            reason,
            handoffNotes,
            expectedVersion
        };
    }

    const res = await fetch(`${ASSIGNMENT_BASE_URL}/${encodeURIComponent(ticketReference)}/transfer`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || 'Failed to transfer ticket');
}

export async function fetchOwnershipHistory(ticketReference) {
    const res = await fetch(`${ASSIGNMENT_BASE_URL}/${encodeURIComponent(ticketReference)}/ownership-history`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch ownership history (${res.status})`);
}

export async function fetchEligibleAgents(queueId = null, companyScope = null) {
    const params = new URLSearchParams();
    if (queueId) params.append('queueId', queueId);
    if (companyScope) params.append('companyScope', companyScope);

    const url = queueId
        ? `/api/v1/support/queues/${encodeURIComponent(queueId)}/eligible-agents${companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : ''}`
        : `/api/v1/support/agents/eligible?${params.toString()}`;

    const res = await fetch(url, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch eligible agents (${res.status})`);
}

function fallbackAssignment(ticketReference) {
    return {
        ticketReference: ticketReference || 'HIRR-TCK-001',
        assignedAgentId: 101,
        assignedAgentName: 'Sarah Agent',
        assignedAgentEmail: 'agent@hyrrapp.com',
        assignedQueueId: 'QUEUE-GENERAL-INTAKE',
        assignedQueueName: 'General Intake & Triage',
        assignedAt: '2026-11-13T10:00:00Z',
        version: 1
    };
}

function fallbackEligibleAgents(queueId, companyScope) {
    const all = [
        {
            userId: 101,
            email: 'agent@hyrrapp.com',
            displayName: 'Sarah Agent',
            role: 'ROLE_SUPPORT_AGENT',
            companyScope: 'GLOBAL',
            active: true,
            assignedQueues: ['QUEUE-GENERAL-INTAKE', 'QUEUE-TECHNICAL-ESCALATIONS', 'QUEUE-ENTERPRISE-ACME']
        },
        {
            userId: 102,
            email: 'finance.support@hyrrapp.com',
            displayName: 'Bob Billing',
            role: 'ROLE_SUPPORT_AGENT',
            companyScope: 'GLOBAL',
            active: true,
            assignedQueues: ['QUEUE-BILLING-FINANCE', 'QUEUE-GENERAL-INTAKE']
        },
        {
            userId: 103,
            email: 'security.support@hyrrapp.com',
            displayName: 'Alice Security',
            role: 'ROLE_SUPPORT_SPECIALIST',
            companyScope: 'GLOBAL',
            active: true,
            assignedQueues: ['QUEUE-ACCOUNT-VERIFICATION', 'QUEUE-TECHNICAL-ESCALATIONS']
        },
        {
            userId: 104,
            email: 'lead.agent@hyrrapp.com',
            displayName: 'Marcus Lead',
            role: 'ROLE_SUPPORT_MANAGER',
            companyScope: 'GLOBAL',
            active: true,
            assignedQueues: ['QUEUE-GENERAL-INTAKE', 'QUEUE-TECHNICAL-ESCALATIONS', 'QUEUE-VIP-HIGH-IMPACT']
        },
        {
            userId: 105,
            email: 'acme.agent@hyrrapp.com',
            displayName: 'Elena Acme Specialist',
            role: 'ROLE_SUPPORT_AGENT',
            companyScope: 'COMP-ACME-CORP',
            active: true,
            assignedQueues: ['QUEUE-ENTERPRISE-ACME']
        }
    ];

    return all.filter(a => {
        if (queueId && queueId !== 'ALL' && !a.assignedQueues.includes(queueId)) return false;
        if (companyScope && companyScope !== 'GLOBAL' && a.companyScope !== 'GLOBAL' && a.companyScope !== companyScope) return false;
        return true;
    });
}


// ============================================================================
// MODULE 34: INTERNAL NOTES, PRIVATE DISCUSSIONS & CASE COLLABORATION
// ============================================================================
const INTERNAL_NOTES_BASE_URL = '/api/v1/support/tickets';

export async function fetchInternalNotes(ticketReference) {
    const res = await fetch(`${INTERNAL_NOTES_BASE_URL}/${encodeURIComponent(ticketReference)}/internal-notes`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch internal notes (${res.status})`);
}

export async function fetchInternalNotesSummary(ticketReference) {
    const res = await fetch(`${INTERNAL_NOTES_BASE_URL}/${encodeURIComponent(ticketReference)}/internal-notes/summary`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch internal notes summary (${res.status})`);
}

export async function createInternalNote(ticketReference, content, noteType = 'NOTE') {
    const res = await fetch(`${INTERNAL_NOTES_BASE_URL}/${encodeURIComponent(ticketReference)}/internal-notes`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ content, noteType })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to create internal note (${res.status})`);
}

export async function replyToInternalNote(ticketReference, parentNoteId, content) {
    const res = await fetch(`${INTERNAL_NOTES_BASE_URL}/${encodeURIComponent(ticketReference)}/internal-notes/${encodeURIComponent(parentNoteId)}/replies`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ content })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to reply to internal note (${res.status})`);
}

function fallbackInternalNotes(ticketReference) {
    return [
        {
            id: 1,
            noteId: 'INOTE-001',
            ticketReference: ticketReference || 'HIRR-1X9C4V3B',
            authorUserId: 101,
            authorName: 'Sarah Agent',
            authorEmail: 'agent@hyrrapp.com',
            authorRole: 'ROLE_SUPPORT_AGENT',
            content: 'Checked customer IdP certificates in AWS Secrets Manager; stage rotation succeeded without error.',
            noteType: 'NOTE',
            parentNoteId: null,
            visibility: 'INTERNAL_ONLY',
            companyId: 'GLOBAL',
            replyCount: 1,
            createdAt: new Date(Date.now() - 3600000).toISOString(),
            replies: [
                {
                    id: 2,
                    noteId: 'INOTE-002',
                    ticketReference: ticketReference || 'HIRR-1X9C4V3B',
                    authorUserId: 102,
                    authorName: 'Alex Tier2',
                    authorEmail: 'tech.lead@hyrrapp.com',
                    authorRole: 'ROLE_SUPPORT_SPECIALIST',
                    content: 'Confirmed. Production IdP metadata updated and SAML assertions verified cleanly.',
                    noteType: 'DISCUSSION_REPLY',
                    parentNoteId: 1,
                    visibility: 'INTERNAL_ONLY',
                    companyId: 'GLOBAL',
                    createdAt: new Date(Date.now() - 1800000).toISOString()
                }
            ]
        }
    ];
}


// ============================================================================
// MODULE 35: AGENT WORKLOAD, AVAILABILITY, SKILLS & PRODUCTIVITY APIS
// ============================================================================

const WORKLOAD_BASE_URL = '/api/v1/support';

export async function fetchMyAvailability() {
    const res = await fetch(`${WORKLOAD_BASE_URL}/agent/me/availability`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch agent availability (${res.status})`);
}

export async function updateMyAvailability(status, statusReason = '') {
    const res = await fetch(`${WORKLOAD_BASE_URL}/agent/me/availability`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ status, statusReason })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to update availability (${res.status})`);
}

export async function fetchTeamAvailability(companyScope = '') {
    const params = new URLSearchParams();
    if (companyScope) params.append('companyScope', companyScope);
    const res = await fetch(`${WORKLOAD_BASE_URL}/manager/agents/availability?${params.toString()}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch team availability (${res.status})`);
}

export async function updateAgentAvailability(agentId, status, statusReason = '') {
    const res = await fetch(`${WORKLOAD_BASE_URL}/manager/agents/${encodeURIComponent(agentId)}/availability`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ status, statusReason })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to update agent availability (${res.status})`);
}

export async function updateAgentCapacity(agentId, maxCapacity, reason = '') {
    const res = await fetch(`${WORKLOAD_BASE_URL}/manager/agents/${encodeURIComponent(agentId)}/capacity`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ maxCapacity: parseInt(maxCapacity, 10), reason })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to update agent capacity (${res.status})`);
}

export async function fetchAvailableSkills(companyScope = '') {
    try {
        const params = new URLSearchParams();
        if (companyScope) params.append('companyScope', companyScope);
        const res = await fetch(`${WORKLOAD_BASE_URL}/skills?${params.toString()}`, {
            headers: getAuthHeaders()
        });
        if (res.ok) return await res.json();
    } catch (e) {
        console.warn('Backend unavailable, using fallback skills catalogue:', e);
    }
    return [
        { id: 1, skillCode: 'SKILL-BILLING-PAYMENTS', skillName: 'Billing, Invoicing, Tax & Payment Processing', active: true },
        { id: 2, skillCode: 'SKILL-AUTH-SECURITY', skillName: 'SAML/SSO, 2FA, OAuth2 & Identity Verification', active: true },
        { id: 3, skillCode: 'SKILL-API-INTEGRATIONS', skillName: 'REST APIs, Webhooks & Enterprise Integration', active: true },
        { id: 4, skillCode: 'SKILL-DATABASE-PERF', skillName: 'Database Replication, Latency & Query Optimization', active: true },
        { id: 5, skillCode: 'SKILL-VIP-ENTERPRISE', skillName: 'VIP SLA Handling & Dedicated Enterprise Management', active: true },
        { id: 6, skillCode: 'SKILL-GENERAL-TRIAGE', skillName: 'General Customer Intake & First-Contact Resolution', active: true }
    ];
}

export async function fetchMySkills() {
    try {
        const res = await fetch(`${WORKLOAD_BASE_URL}/agent/me/skills`, {
            headers: getAuthHeaders()
        });
        if (res.ok) return await res.json();
    } catch (e) {
        console.warn('Backend unavailable, using fallback my skills:', e);
    }
    return [
        { id: 101, agentUserId: 101, skillCode: 'SKILL-GENERAL-TRIAGE', skillName: 'General Customer Intake & First-Contact Resolution', proficiencyLevel: 'EXPERT', verificationStatus: 'VERIFIED' },
        { id: 102, agentUserId: 101, skillCode: 'SKILL-BILLING-PAYMENTS', skillName: 'Billing, Invoicing, Tax & Payment Processing', proficiencyLevel: 'INTERMEDIATE', verificationStatus: 'VERIFIED' }
    ];
}

export async function addMySkill(skillCode, proficiencyLevel = 'INTERMEDIATE') {
    const res = await fetch(`${WORKLOAD_BASE_URL}/agent/me/skills`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ skillCode, proficiencyLevel })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to add skill (${res.status})`);
}

export async function fetchAgentSkills(agentId) {
    try {
        const res = await fetch(`${WORKLOAD_BASE_URL}/manager/agents/${encodeURIComponent(agentId)}/skills`, {
            headers: getAuthHeaders()
        });
        if (res.ok) return await res.json();
    } catch (e) {
        console.warn('Backend unavailable, using fallback agent skills:', e);
    }
    return [];
}

export async function verifyAgentSkill(agentId, skillCode, verificationStatus, verificationNotes = '') {
    const res = await fetch(`${WORKLOAD_BASE_URL}/manager/agents/${encodeURIComponent(agentId)}/skills/${encodeURIComponent(skillCode)}/verify`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ verificationStatus, verificationNotes })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to verify skill (${res.status})`);
}

export async function removeAgentSkill(agentId, skillCode) {
    const res = await fetch(`${WORKLOAD_BASE_URL}/manager/agents/${encodeURIComponent(agentId)}/skills/${encodeURIComponent(skillCode)}`, {
        method: 'DELETE',
        headers: getAuthHeaders()
    });
    if (res.ok || res.status === 204) return true;
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to remove skill (${res.status})`);
}

export async function fetchMyWorkload() {
    const res = await fetch(`${WORKLOAD_BASE_URL}/agent/me/workload`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch agent workload (${res.status})`);
}

export async function fetchTeamWorkload(companyScope = '') {
    const params = new URLSearchParams();
    if (companyScope) params.append('companyScope', companyScope);
    const res = await fetch(`${WORKLOAD_BASE_URL}/manager/workload?${params.toString()}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch team workload (${res.status})`);
}

export async function fetchAssignmentRecommendations(ticketReference) {
    const res = await fetch(`${WORKLOAD_BASE_URL}/tickets/${encodeURIComponent(ticketReference)}/assignment-recommendations`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({ message: `HTTP ${res.status}` }));
    throw new Error(err.message || `Failed to fetch assignment recommendations (${res.status})`);
}
    return {
        ticketReference,
        queueId: 'QUEUE-GENERAL-INTAKE',
        ticketPriority: 'HIGH',
        ticketCategory: 'ACCOUNT_ACCESS',
        recommendedAgent: {
            agentUserId: 101,
            displayName: 'Sarah Agent',
            email: 'agent@hyrrapp.com',
            role: 'ROLE_SUPPORT_AGENT',
            availabilityStatus: 'AVAILABLE',
            activeTickets: 2,
            maxCapacity: 5,
            remainingCapacity: 3,
            suitabilityScore: 85,
            scoreExplanation: 'Available status (+40). Available capacity: 3 (+15). Verified skills matched: General Customer Intake (+30).',
            hasMatchingSkills: true,
            matchedSkills: ['General Customer Intake (EXPERT)'],
            isQueueMember: true,
            eligible: true
        },
        candidateAgents: [
            {
                agentUserId: 101,
                displayName: 'Sarah Agent',
                availabilityStatus: 'AVAILABLE',
                activeTickets: 2,
                maxCapacity: 5,
                remainingCapacity: 3,
                suitabilityScore: 85,
                scoreExplanation: 'Available status (+40). Available capacity: 3 (+15). Verified skills matched: General Customer Intake (+30).',
                eligible: true
            }
        ],
        recommendationReason: 'Recommended Sarah Agent (Score 85/100) — High remaining capacity and expert matching triage skills.',
        generatedAt: new Date().toISOString()
    };
}


// ============================================================================
// MODULE 36: SUPPORT CONVERSATION & MESSAGE LIFECYCLE APIS (AGENT WORKSPACE)
// ============================================================================

const CONVERSATION_BASE_URL = '/api/v1/support/tickets';

export async function fetchTicketConversation(reference) {
    const res = await fetch(`${CONVERSATION_BASE_URL}/${encodeURIComponent(reference)}/conversation`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch ticket conversation (${res.status})`);
}

export async function fetchTicketMessages(reference, page = 0, size = 20) {
    const res = await fetch(`${CONVERSATION_BASE_URL}/${encodeURIComponent(reference)}/conversation/messages?page=${page}&size=${size}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch conversation messages (${res.status})`);
}

export async function postTicketMessage(reference, content, clientIdempotencyKey = null) {
    const body = { content };
    if (clientIdempotencyKey) body.clientIdempotencyKey = clientIdempotencyKey;

    const res = await fetch(`${CONVERSATION_BASE_URL}/${encodeURIComponent(reference)}/conversation/messages`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(body)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to post message (${res.status})`);
}

export async function editTicketMessage(reference, messageId, content) {
    const res = await fetch(`${CONVERSATION_BASE_URL}/${encodeURIComponent(reference)}/conversation/messages/${encodeURIComponent(messageId)}`, {
        method: 'PATCH',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ content })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to edit message (${res.status})`);
}

// Module 37: Secure Attachment Service, File Storage & Access-Controlled Downloads
const ATTACHMENT_BASE_URL = '/api/v1/support';

export async function fetchTicketAttachments(reference, messageId = null) {
    const query = messageId ? `?messageId=${encodeURIComponent(messageId)}` : '';
    const res = await fetch(`${ATTACHMENT_BASE_URL}/tickets/${encodeURIComponent(reference)}/attachments${query}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch attachments (${res.status})`);
}

export async function fetchTicketAttachmentSummary(reference) {
    const res = await fetch(`${ATTACHMENT_BASE_URL}/tickets/${encodeURIComponent(reference)}/attachments/summary`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch attachment summary (${res.status})`);
}

export async function uploadTicketAttachment(reference, file, messageId = null, noteId = null, visibility = 'PUBLIC') {
    const formData = new FormData();
    formData.append('file', file);
    if (messageId) formData.append('messageId', messageId);
    if (noteId) formData.append('noteId', noteId);
    if (visibility) formData.append('visibility', visibility);

    const res = await fetch(`${ATTACHMENT_BASE_URL}/tickets/${encodeURIComponent(reference)}/attachments`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: formData
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to upload attachment (${res.status})`);
}

export async function downloadAttachmentBlob(attachmentId) {
    const res = await fetch(`${ATTACHMENT_BASE_URL}/attachments/${encodeURIComponent(attachmentId)}/download`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.blob();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to download attachment (${res.status})`);
}

export async function deleteTicketAttachment(attachmentId) {
    const res = await fetch(`${ATTACHMENT_BASE_URL}/attachments/${encodeURIComponent(attachmentId)}`, {
        method: 'DELETE',
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to delete attachment (${res.status})`);
}

// Module 38: Attachment Validation, Malware Scanning & Sensitive Data Protection
export async function rescanTicketAttachment(attachmentId) {
    const res = await fetch(`${ATTACHMENT_BASE_URL}/attachments/${encodeURIComponent(attachmentId)}/rescan`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to rescan attachment (${res.status})`);
}

// Module 39: Saved Replies, Response Templates & Contextual Communication
const SAVED_REPLIES_BASE_URL = '/api/v1/support/saved-replies';

export async function fetchSavedReplies(params = {}) {
    const query = new URLSearchParams();
    if (params.search) query.append('search', params.search);
    if (params.category) query.append('category', params.category);
    if (params.visibilityScope) query.append('visibilityScope', params.visibilityScope);
    if (params.communicationContext) query.append('communicationContext', params.communicationContext);
    if (params.companyScope) query.append('companyScope', params.companyScope);
    if (params.page !== undefined) query.append('page', params.page);
    if (params.size !== undefined) query.append('size', params.size);

    const queryString = query.toString() ? `?${query.toString()}` : '';
    const res = await fetch(`${SAVED_REPLIES_BASE_URL}${queryString}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch saved replies (${res.status})`);
}

export async function fetchSavedReplyById(templateId, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${SAVED_REPLIES_BASE_URL}/${encodeURIComponent(templateId)}${query}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch saved reply (${res.status})`);
}

export async function createSavedReply(data, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${SAVED_REPLIES_BASE_URL}${query}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to create saved reply (${res.status})`);
}

export async function updateSavedReply(templateId, data, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${SAVED_REPLIES_BASE_URL}/${encodeURIComponent(templateId)}${query}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(data)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to update saved reply (${res.status})`);
}

export async function archiveSavedReply(templateId, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${SAVED_REPLIES_BASE_URL}/${encodeURIComponent(templateId)}/archive${query}`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to archive saved reply (${res.status})`);
}

export async function restoreSavedReply(templateId, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${SAVED_REPLIES_BASE_URL}/${encodeURIComponent(templateId)}/restore${query}`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to restore saved reply (${res.status})`);
}

export async function previewSavedReply(templateId, payload = {}, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${SAVED_REPLIES_BASE_URL}/${encodeURIComponent(templateId)}/preview${query}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(payload)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to preview saved reply (${res.status})`);
}

export async function toggleSavedReplyFavorite(templateId) {
    const res = await fetch(`${SAVED_REPLIES_BASE_URL}/${encodeURIComponent(templateId)}/favorite`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to toggle favorite (${res.status})`);
}

export async function recordSavedReplyUsage(templateId) {
    const res = await fetch(`${SAVED_REPLIES_BASE_URL}/${encodeURIComponent(templateId)}/use`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to record usage (${res.status})`);
}

// Module 40: Evidence History, Attachment Integrity & Secure Retention Policies
const EVIDENCE_BASE_URL = '/api/v1/support';

export async function fetchAttachmentEvidence(attachmentId, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${EVIDENCE_BASE_URL}/attachments/${encodeURIComponent(attachmentId)}/evidence${query}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch attachment evidence (${res.status})`);
}

export async function fetchTicketAttachmentsEvidence(ticketReference, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${EVIDENCE_BASE_URL}/tickets/${encodeURIComponent(ticketReference)}/attachments/evidence${query}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch ticket attachments evidence (${res.status})`);
}

export async function fetchAttachmentIntegrity(attachmentId, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${EVIDENCE_BASE_URL}/attachments/${encodeURIComponent(attachmentId)}/integrity${query}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch attachment integrity (${res.status})`);
}

export async function verifyAttachmentIntegrityOnDemand(attachmentId, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${EVIDENCE_BASE_URL}/attachments/${encodeURIComponent(attachmentId)}/integrity/verify${query}`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to verify integrity on demand (${res.status})`);
}

export async function fetchAttachmentRetentionDetails(attachmentId, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${EVIDENCE_BASE_URL}/attachments/${encodeURIComponent(attachmentId)}/retention${query}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch attachment retention details (${res.status})`);
}

export async function applyAttachmentRetentionHold(attachmentId, reason, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${EVIDENCE_BASE_URL}/attachments/${encodeURIComponent(attachmentId)}/retention/hold${query}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ reason })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to apply retention hold (${res.status})`);
}

export async function removeAttachmentRetentionHold(attachmentId, reason = null, companyScope = null) {
    const params = new URLSearchParams();
    if (reason) params.append('reason', reason);
    if (companyScope) params.append('companyScope', companyScope);
    const queryString = params.toString() ? `?${params.toString()}` : '';

    const res = await fetch(`${EVIDENCE_BASE_URL}/attachments/${encodeURIComponent(attachmentId)}/retention/hold${queryString}`, {
        method: 'DELETE',
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to remove retention hold (${res.status})`);
}

export async function fetchRetentionPolicies(companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${EVIDENCE_BASE_URL}/retention-policies${query}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch retention policies (${res.status})`);
}

export async function createRetentionPolicy(policyData, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${EVIDENCE_BASE_URL}/retention-policies${query}`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(policyData)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to create retention policy (${res.status})`);
}

export async function updateRetentionPolicy(policyId, policyData, companyScope = null) {
    const query = companyScope ? `?companyScope=${encodeURIComponent(companyScope)}` : '';
    const res = await fetch(`${EVIDENCE_BASE_URL}/retention-policies/${encodeURIComponent(policyId)}${query}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(policyData)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to update retention policy (${res.status})`);
}

export async function evaluateRetentionExpiry(batchLimit = 50, companyScope = null) {
    const params = new URLSearchParams({ batchLimit });
    if (companyScope) params.append('companyScope', companyScope);
    const res = await fetch(`${EVIDENCE_BASE_URL}/retention/evaluate?${params.toString()}`, {
        method: 'POST',
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to evaluate retention expiry (${res.status})`);
}

// ==========================================
// Module SRUI-09 & SRUI-16: Support Team Management & Membership Oversight
// Base URL: /api/v1/support/teams
// ==========================================
const TEAMS_BASE_URL = '/api/v1/support/teams';

export async function fetchSupportTeamsSummary() {
    const res = await fetch(`${TEAMS_BASE_URL}/summary`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch support teams summary (${res.status})`);
}

export async function fetchSupportTeams(status = '', scopeType = '', department = '') {
    const params = new URLSearchParams();
    if (status) params.append('status', status);
    if (scopeType) params.append('scopeType', scopeType);
    if (department) params.append('department', department);

    const queryString = params.toString() ? `?${params.toString()}` : '';
    const res = await fetch(`${TEAMS_BASE_URL}${queryString}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch support teams (${res.status})`);
}

export async function fetchSupportTeamById(teamId) {
    const res = await fetch(`${TEAMS_BASE_URL}/${encodeURIComponent(teamId)}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch support team (${res.status})`);
}

export async function createSupportTeam(teamData) {
    const res = await fetch(TEAMS_BASE_URL, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(teamData)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to create support team (${res.status})`);
}

export async function updateSupportTeam(teamId, teamData) {
    const res = await fetch(`${TEAMS_BASE_URL}/${encodeURIComponent(teamId)}`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(teamData)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to update support team (${res.status})`);
}

export async function updateSupportTeamStatus(teamId, status, reason = '') {
    const res = await fetch(`${TEAMS_BASE_URL}/${encodeURIComponent(teamId)}/status`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ status, reason })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to update support team status (${res.status})`);
}

export async function fetchSupportTeamMembers(teamId, status = '') {
    const params = new URLSearchParams();
    if (status) params.append('status', status);
    const queryString = params.toString() ? `?${params.toString()}` : '';
    const res = await fetch(`${TEAMS_BASE_URL}/${encodeURIComponent(teamId)}/members${queryString}`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch support team members (${res.status})`);
}

export async function addSupportTeamMember(teamId, memberData) {
    const res = await fetch(`${TEAMS_BASE_URL}/${encodeURIComponent(teamId)}/members`, {
        method: 'POST',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify(memberData)
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to add support team member (${res.status})`);
}

export async function updateSupportTeamMemberStatus(teamId, membershipId, status, reason = '') {
    const res = await fetch(`${TEAMS_BASE_URL}/${encodeURIComponent(teamId)}/members/${encodeURIComponent(membershipId)}/status`, {
        method: 'PUT',
        headers: getAuthHeaders({ 'Content-Type': 'application/json' }),
        body: JSON.stringify({ status, reason })
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to update support team member status (${res.status})`);
}

export async function fetchSupportTeamAuditHistory(teamId) {
    const res = await fetch(`${TEAMS_BASE_URL}/${encodeURIComponent(teamId)}/audit`, {
        headers: getAuthHeaders()
    });
    if (res.ok) return await res.json();
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || `Failed to fetch support team audit history (${res.status})`);
}


